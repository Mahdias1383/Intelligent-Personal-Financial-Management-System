package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.FinancialHealthCheckEngine
import com.example.domain.FinancialHealthCheckReport
import com.example.domain.FinancialHealthCheckStatus
import com.example.domain.HealthCheckSensitivity
import com.example.domain.SpendingDeviationFinding
import com.example.domain.SpendingDeviationSeverity
import com.example.notification.FinancialHealthCheckNotificationManager
import com.example.ui.TarazinoUiState
import com.example.ui.animation.LocalAnimationController
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.abs

/**
 * Interactive Periodic Financial Health Check & Spending Anomaly Advisor Card.
 *
 * Compares live transaction patterns against multi-month historical norms, surfaces
 * quantified spending deviations with actionable Persian coaching tips, and lets users
 * configure periodic WorkManager monitoring (cadence + sensitivity) or run an instant check.
 */
@Composable
fun FinancialHealthCheckCard(
    uiState: TarazinoUiState,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onShowToast: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalTarazinoColors.current
    val animController = LocalAnimationController.current

    var isPeriodicEnabled by remember {
        mutableStateOf(FinancialHealthCheckNotificationManager.isHealthCheckEnabled(context))
    }
    var intervalHours by remember {
        mutableLongStateOf(FinancialHealthCheckNotificationManager.getCheckIntervalHours(context))
    }
    var sensitivity by remember {
        mutableStateOf(FinancialHealthCheckNotificationManager.getSensitivity(context))
    }
    var lastCheckedJalali by remember {
        mutableStateOf(FinancialHealthCheckNotificationManager.getLastCheckedJalali(context))
    }

    val todayJalali = remember { JalaliCalendarEngine.todayJalali() }

    val report: FinancialHealthCheckReport = remember(
        uiState.budgetCategories,
        uiState.obligations,
        uiState.installments,
        uiState.counterparties,
        uiState.recurringBills,
        uiState.events,
        uiState.preferences.monthlyIncomeToman,
        sensitivity,
        currencyUnit,
        privacyMasked,
        todayJalali
    ) {
        FinancialHealthCheckEngine.analyze(
            budgetCategories = uiState.budgetCategories,
            obligations = uiState.obligations,
            installments = uiState.installments,
            counterparties = uiState.counterparties,
            recurringBills = uiState.recurringBills,
            events = uiState.events,
            monthlyIncomeToman = uiState.preferences.monthlyIncomeToman,
            sensitivity = sensitivity,
            todayJalali = todayJalali,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            FinancialHealthCheckNotificationManager.setHealthCheckEnabled(context, true)
            isPeriodicEnabled = true
            val posted = FinancialHealthCheckNotificationManager.postHealthCheckNotification(
                context = context,
                report = report,
                forceEvenIfHealthy = true
            )
            lastCheckedJalali = FinancialHealthCheckNotificationManager.getLastCheckedJalali(context)
            onShowToast(
                if (posted) {
                    "چکاپ سلامت مالی اجرا و اعلان توصیه‌ها ارسال شد."
                } else {
                    "چکاپ سلامت مالی بروزرسانی شد."
                }
            )
        } else {
            onShowToast("برای دریافت اعلان چکاپ دوره‌ای، مجوز اعلان سیستم را فعال کنید.")
        }
    }

    val statusAccent = when (report.status) {
        FinancialHealthCheckStatus.HEALTHY_ON_NORM -> ext.positive
        FinancialHealthCheckStatus.MILD_DEVIATION -> ext.warning
        FinancialHealthCheckStatus.SIGNIFICANT_DEVIATION -> ext.warning
        FinancialHealthCheckStatus.CRITICAL_ANOMALY -> ext.danger
        FinancialHealthCheckStatus.INSUFFICIENT_HISTORY -> MaterialTheme.colorScheme.primary
    }

    val ringSweep = rememberSpringFloatAnimatable(
        targetValue = (report.healthScore / 100f).coerceIn(0f, 1f),
        initialValue = 0f,
        springSpec = animController.floatSpringSpec
    ).value

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = statusAccent.copy(alpha = 0.48f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("financial_health_check_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =====================================================================
            // 1. HEADER & HEALTH SCORE RING GAUGE
            // =====================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(66.dp)
                ) {
                    val trackColor = statusAccent.copy(alpha = 0.16f)
                    Canvas(modifier = Modifier.size(66.dp)) {
                        val strokeW = 7.dp.toPx()
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        val topLeft = Offset(strokeW / 2f, strokeW / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = statusAccent,
                            startAngle = -90f,
                            sweepAngle = 360f * ringSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = PersianCurrencyEngine.toPersianDigits(report.healthScore.toString()),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = statusAccent
                        )
                        Text(
                            text = "از ۱۰۰",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HealthAndSafety,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "چکاپ هوشمند سلامت مالی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusAccent.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = report.status.badgeFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }

                    Text(
                        text = buildString {
                            append("مقایسه ${report.shamsiMonthNameFa} با ")
                            append(
                                if (report.historicalMonthsAnalyzedCount > 0) {
                                    "سابقه ${PersianCurrencyEngine.toPersianDigits(report.historicalMonthsAnalyzedCount.toString())} ماه گذشته"
                                } else {
                                    "سقف بودجه تعریف‌شده"
                                }
                            )
                            if (lastCheckedJalali.isNotBlank()) {
                                append(" • آخرین چکاپ: ${PersianCurrencyEngine.toPersianDigits(lastCheckedJalali)}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // =====================================================================
            // 2. HISTORICAL NORM VS. CURRENT SPEND COMPARISON STRIP
            // =====================================================================
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "میانگین تاریخی ماهانه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(
                                report.historicalMonthlyMeanToman,
                                currencyUnit
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "برآورد مخارج این ماه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (privacyMasked) "•••" else PersianCurrencyEngine.formatCompactAmount(
                                report.currentMonthProjectedSpendToman,
                                currencyUnit
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusAccent
                        )
                    }

                    Column(
                        modifier = Modifier.weight(0.9f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "انحراف از الگو",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val sign = if (report.overallDeviationPercent > 0) "+" else if (report.overallDeviationPercent < 0) "-" else ""
                        Text(
                            text = "$sign${PersianCurrencyEngine.toPersianDigits(abs(report.overallDeviationPercent).toString())}٪",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = if (report.overallDeviationPercent > sensitivity.thresholdPercent) statusAccent else ext.positive
                        )
                        report.overallZScore?.let { z ->
                            val zStr = String.format(Locale.US, "%.1f", z).replace(".", "٫")
                            Text(
                                text = "Z=${PersianCurrencyEngine.toPersianDigits(zStr)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // =====================================================================
            // 3. DETECTED DEVIATIONS & ACTIONABLE TIPS
            // =====================================================================
            if (report.findings.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.findings.take(3).forEach { finding ->
                        DeviationFindingItemCard(
                            finding = finding,
                            currencyUnit = currencyUnit,
                            privacyMasked = privacyMasked
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.positive.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = ext.positive,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "هیچ انحراف غیرعادی در الگوی مخارج مشاهده نشد",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = report.actionableTipsFa.firstOrNull().orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // =====================================================================
            // 4. PERIODIC BACKGROUND MONITORING & SENSITIVITY CONTROLS
            // =====================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = if (isPeriodicEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "پایش خودکار دوره‌ای و اعلان هشدار",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "تحلیل پس‌زمینه و ارسال راهکار عملی در صورت جهش مخارج",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isPeriodicEnabled,
                    onCheckedChange = { enabled ->
                        isPeriodicEnabled = enabled
                        FinancialHealthCheckNotificationManager.setHealthCheckEnabled(context, enabled)
                        if (enabled) {
                            FinancialHealthCheckNotificationManager.enqueueBackgroundHealthCheck(context)
                            onShowToast("چکاپ دوره‌ای سلامت مالی در پس‌زمینه فعال شد.")
                        } else {
                            onShowToast("پایش خودکار دوره‌ای سلامت مالی متوقف شد.")
                        }
                    },
                    modifier = Modifier.testTag("financial_health_check_periodic_switch")
                )
            }

            // Sensitivity chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "حساسیت تشخیص انحراف:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HealthCheckSensitivity.entries.forEach { option ->
                        val selected = sensitivity == option
                        FilterChip(
                            selected = selected,
                            onClick = {
                                sensitivity = option
                                FinancialHealthCheckNotificationManager.setSensitivity(context, option)
                                if (isPeriodicEnabled) {
                                    FinancialHealthCheckNotificationManager.enqueueBackgroundHealthCheck(context)
                                }
                            },
                            label = {
                                Text(
                                    text = option.shortLabelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = statusAccent.copy(alpha = 0.16f),
                                selectedLabelColor = statusAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("health_check_sensitivity_${option.name.lowercase()}")
                        )
                    }
                }
            }

            // Periodic Check Cadence Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "بازه چکاپ دوره‌ای:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val cadences = listOf(
                    24L to "روزانه (۲۴ ساعت)",
                    72L to "هر ۳ روز",
                    168L to "هفتگی"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cadences.forEach { (hours, label) ->
                        val selected = intervalHours == hours
                        FilterChip(
                            selected = selected,
                            onClick = {
                                intervalHours = hours
                                FinancialHealthCheckNotificationManager.setCheckIntervalHours(context, hours)
                                onShowToast("بازه چکاپ دوره‌ای روی «$label» تنظیم شد.")
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("health_check_cadence_$hours")
                        )
                    }
                }
            }

            // Run Instant Health Check & Send Notification CTA
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !FinancialHealthCheckNotificationManager.hasNotificationPermission(context)
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val posted = FinancialHealthCheckNotificationManager.postHealthCheckNotification(
                            context = context,
                            report = report,
                            forceEvenIfHealthy = true
                        )
                        lastCheckedJalali = FinancialHealthCheckNotificationManager.getLastCheckedJalali(context)
                        onShowToast(
                            if (posted) {
                                "چکاپ سلامت مالی انجام شد و اعلان توصیه‌ها ارسال گردید."
                            } else {
                                "چکاپ سلامت مالی انجام شد (اعلان سیستم غیرفعال است)."
                            }
                        )
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = statusAccent,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("financial_health_check_run_now_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "اجرای فوری چکاپ و ارسال اعلان توصیه‌ها",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DeviationFindingItemCard(
    finding: SpendingDeviationFinding,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
) {
    val ext = LocalTarazinoColors.current
    val accent = when (finding.severity) {
        SpendingDeviationSeverity.CRITICAL -> ext.danger
        SpendingDeviationSeverity.WARNING -> ext.warning
        SpendingDeviationSeverity.INFO -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("health_check_finding_${finding.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (finding.severity == SpendingDeviationSeverity.CRITICAL) {
                        Icons.Default.ReportProblem
                    } else {
                        Icons.Default.WarningAmber
                    },
                    contentDescription = finding.severity.labelFa,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = finding.titleFa,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = finding.severity.labelFa,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = finding.detailFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Actionable Tip Callout Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = if (ext.isDark) 0.55f else 0.85f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lightbulb,
                    contentDescription = "پیشنهاد عملی",
                    tint = ext.positive,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "پیشنهاد عملی:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = ext.positive
                    )
                    Text(
                        text = finding.actionableTipFa,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
