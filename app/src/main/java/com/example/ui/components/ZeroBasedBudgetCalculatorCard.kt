package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.data.InstallmentEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.domain.ZeroBasedBucketAllocation
import com.example.domain.ZeroBasedBucketType
import com.example.domain.ZeroBasedBudgetPlan
import com.example.domain.ZeroBasedBudgetPreset
import com.example.domain.ZeroBasedBudgetingEngine
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.roundToInt

/**
 * Interactive Automated Zero-Based Budgeting Calculator Card.
 *
 * Distributes 100% of monthly income (`unassigned == 0`) into Needs, Wants, and Debt Repayment
 * buckets, anchored to the user's real Room installments and recurring bills, with one-tap sync
 * to the Monthly Budget Tracker.
 */
@Composable
fun ZeroBasedBudgetCalculatorCard(
    savedMonthlyIncomeToman: Long,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    recurringBills: List<RecurringBillEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onApplyZeroBasedPlan: (ZeroBasedBudgetPlan) -> Unit,
    onShowToast: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current

    var draftIncomeToman by remember {
        mutableLongStateOf(savedMonthlyIncomeToman.coerceAtLeast(10_000_000L))
    }
    LaunchedEffect(savedMonthlyIncomeToman) {
        if (savedMonthlyIncomeToman > 0L) {
            draftIncomeToman = savedMonthlyIncomeToman
        }
    }

    var selectedPreset by remember { mutableStateOf(ZeroBasedBudgetPreset.AUTO_SMART) }
    var customPercents by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
    var expandedBucket by remember { mutableStateOf<ZeroBasedBucketType?>(ZeroBasedBucketType.DEBT_REPAYMENT) }
    var showFullScreenModal by remember { mutableStateOf(false) }

    val plan = remember(
        draftIncomeToman,
        obligations,
        installments,
        recurringBills,
        selectedPreset,
        customPercents
    ) {
        ZeroBasedBudgetingEngine.calculatePlan(
            monthlyIncomeToman = draftIncomeToman,
            obligations = obligations,
            installments = installments,
            recurringBills = recurringBills,
            preset = selectedPreset,
            customPercentages = customPercents
        )
    }

    val hasDebtShortfall = plan.debtBucket.shortfallToman > 0L
    val heroAccent = if (hasDebtShortfall) Color(0xFFEB904C) else ext.positive

    TarazinoGlassCard(
        cornerRadius = 26.dp,
        accentBorderColor = heroAccent.copy(alpha = 0.34f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("zero_based_budget_calculator_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 1. Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = "ماشین‌حساب بودجه صفرمبنا",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ماشین‌حساب بودجه صفرمبنا (Zero-Based)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "توزیع خودکار ۱۰۰٪ درآمد در نیازها، خواسته‌ها و بازپرداخت بدهی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { showFullScreenModal = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("zbb_open_fullscreen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInFull,
                        contentDescription = "باز کردن استودیوی بودجه صفرمبنا",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // 2. Interactive Income Stepper + Zero-Unassigned Guarantee Pill
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "درآمد ماهانه مبنا (${plan.monthLabelFa})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TarazinoStatusPill(
                            text = if (plan.isFullyBalancedZeroBased) "تخصیص‌نیافته: ۰ ✓" else "تنظیم نشده",
                            accentColor = if (plan.isFullyBalancedZeroBased) ext.positive else ext.danger
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { draftIncomeToman = (draftIncomeToman - 5_000_000L).coerceAtLeast(1_000_000L) },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .testTag("zbb_income_minus_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "کاهش ۵ میلیون تومان از درآمد",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = formatZbbMoney(draftIncomeToman, currencyUnit, privacyMasked),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "۱۰۰٪ توزیع‌شده در ۳ سبد اصلی",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = { draftIncomeToman = (draftIncomeToman + 5_000_000L).coerceAtMost(500_000_000L) },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .testTag("zbb_income_plus_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "افزایش ۵ میلیون تومان به درآمد",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 3. Automated Strategy Preset Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZeroBasedBudgetPreset.entries.forEach { preset ->
                    val isSelected = selectedPreset == preset && customPercents == null
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                selectedPreset = preset
                                customPercents = null
                            }
                            .testTag("zbb_preset_${preset.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            if (preset == ZeroBasedBudgetPreset.AUTO_SMART) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = preset.labelFa,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. Animated 3-Bucket Zero-Based Allocation Strip
            ZeroBasedProportionalAllocationBar(
                needsPct = plan.needsBucket.targetPercent,
                wantsPct = plan.wantsBucket.targetPercent,
                debtPct = plan.debtBucket.targetPercent
            )

            // 5. Status / Mandatory Debt Coverage Callout
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = heroAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (hasDebtShortfall) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = heroAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = plan.statusHeadlineFa,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 6. Interactive 3 Bucket Cards with Zero-Sum Auto-Rebalancing Sliders & Line Items
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                plan.buckets.forEach { bucket ->
                    ZeroBasedBucketCardItem(
                        bucket = bucket,
                        isExpanded = expandedBucket == bucket.type,
                        currencyUnit = currencyUnit,
                        privacyMasked = privacyMasked,
                        onToggleExpand = {
                            expandedBucket = if (expandedBucket == bucket.type) null else bucket.type
                        },
                        onSliderChange = { newPct ->
                            customPercents = ZeroBasedBudgetingEngine.rebalancePercentages(
                                editedBucket = bucket.type,
                                newPercent = newPct,
                                currentNeedsPct = plan.needsBucket.targetPercent,
                                currentWantsPct = plan.wantsBucket.targetPercent,
                                currentDebtPct = plan.debtBucket.targetPercent
                            )
                        }
                    )
                }
            }

            // 7. Action Buttons (Apply to Monthly Budget & Expand Studio)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onApplyZeroBasedPlan(plan) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("zbb_apply_plan_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "اعمال در بودجه ماهانه",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = { showFullScreenModal = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("zbb_studio_details_btn")
                ) {
                    Text(
                        text = "جزئیات کامل",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }

    if (showFullScreenModal) {
        ZeroBasedBudgetCalculatorDialog(
            initialIncomeToman = draftIncomeToman,
            initialPreset = selectedPreset,
            initialCustomPercents = customPercents,
            obligations = obligations,
            installments = installments,
            recurringBills = recurringBills,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onApplyZeroBasedPlan = { appliedPlan ->
                draftIncomeToman = appliedPlan.monthlyIncomeToman
                selectedPreset = appliedPlan.preset
                onApplyZeroBasedPlan(appliedPlan)
                showFullScreenModal = false
            },
            onShowToast = onShowToast,
            onDismiss = { showFullScreenModal = false }
        )
    }
}

@Composable
internal fun ZeroBasedProportionalAllocationBar(
    needsPct: Int,
    wantsPct: Int,
    debtPct: Int
) {
    val needsFrac by animateFloatAsState(
        targetValue = (needsPct / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "zbb_needs_frac"
    )
    val wantsFrac by animateFloatAsState(
        targetValue = (wantsPct / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 260f),
        label = "zbb_wants_frac"
    )
    val debtFrac = (1f - needsFrac - wantsFrac).coerceAtLeast(0f)

    val needsColor = Color(ZeroBasedBucketType.NEEDS.colorHex)
    val wantsColor = Color(ZeroBasedBucketType.WANTS.colorHex)
    val debtColor = Color(ZeroBasedBucketType.DEBT_REPAYMENT.colorHex)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(CircleShape)
        ) {
            val gapPx = 3.dp.toPx()
            val wNeeds = (size.width * needsFrac - gapPx / 2f).coerceAtLeast(0f)
            val wWants = (size.width * wantsFrac - gapPx).coerceAtLeast(0f)
            val xWants = wNeeds + gapPx
            val xDebt = xWants + wWants + gapPx
            val wDebt = (size.width - xDebt).coerceAtLeast(0f)
            val corner = CornerRadius(size.height / 2f, size.height / 2f)

            if (wNeeds > 0f) {
                drawRoundRect(
                    color = needsColor,
                    topLeft = Offset(0f, 0f),
                    size = Size(wNeeds, size.height),
                    cornerRadius = corner
                )
            }
            if (wWants > 0f) {
                drawRoundRect(
                    color = wantsColor,
                    topLeft = Offset(xWants, 0f),
                    size = Size(wWants, size.height),
                    cornerRadius = corner
                )
            }
            if (wDebt > 0f) {
                drawRoundRect(
                    color = debtColor,
                    topLeft = Offset(xDebt, 0f),
                    size = Size(wDebt, size.height),
                    cornerRadius = corner
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BucketLegendDot("نیازها ${needsPct}٪", needsColor)
            BucketLegendDot("خواسته‌ها ${wantsPct}٪", wantsColor)
            BucketLegendDot("بدهی ${debtPct}٪", debtColor)
        }
    }
}

@Composable
private fun BucketLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
internal fun ZeroBasedBucketCardItem(
    bucket: ZeroBasedBucketAllocation,
    isExpanded: Boolean,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onToggleExpand: () -> Unit,
    onSliderChange: (Int) -> Unit
) {
    val accent = Color(bucket.type.colorHex)
    val valueRange = when (bucket.type) {
        ZeroBasedBucketType.NEEDS -> 25f..95f
        ZeroBasedBucketType.WANTS -> 0f..70f
        ZeroBasedBucketType.DEBT_REPAYMENT -> 5f..75f
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("zbb_bucket_${bucket.type.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Column {
                        Text(
                            text = bucket.type.labelFa,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = bucket.type.subtitleFa,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatZbbMoney(bucket.allocatedToman, currencyUnit, privacyMasked),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black),
                            color = accent
                        )
                        Text(
                            text = "${bucket.targetPercent}٪ درآمد",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "بستن زیرمجموعه‌ها" else "مشاهده زیرمجموعه‌ها",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Live Zero-Sum Rebalancing Slider
            Slider(
                value = bucket.targetPercent.toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { raw -> onSliderChange(raw.roundToInt()) },
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = accent.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("zbb_slider_${bucket.type.id}")
            )

            // Expandable Line Items inside this Bucket
            AnimatedVisibility(visible = isExpanded && bucket.lineItems.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    bucket.lineItems.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Text(
                                        text = item.titleFa,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.noteFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatZbbMoney(item.allocatedToman, currencyUnit, privacyMasked),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = accent
                                    )
                                    Text(
                                        text = "${item.shareOfIncomePercent}٪ کل",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun formatZbbMoney(
    amountToman: Long,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean
): String {
    return PersianCurrencyEngine.formatAmount(
        amountToman = amountToman,
        unit = currencyUnit,
        includeUnit = true,
        privacyMasked = privacyMasked
    )
}
