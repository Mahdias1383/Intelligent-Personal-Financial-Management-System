package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.AchievementBadgeIconKey
import com.example.domain.AchievementBadgeTier
import com.example.domain.DebtAchievementBadgeEngine
import com.example.domain.DebtAchievementBadgeItem
import com.example.domain.DebtAchievementProgressReport
import com.example.ui.theme.LocalTarazinoColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal fun resolveAchievementIcon(iconKey: AchievementBadgeIconKey): ImageVector = when (iconKey) {
    AchievementBadgeIconKey.SPARK -> Icons.Default.AutoAwesome
    AchievementBadgeIconKey.ROCKET -> Icons.Default.RocketLaunch
    AchievementBadgeIconKey.SHIELD_QUARTER -> Icons.Default.Shield
    AchievementBadgeIconKey.BOLT -> Icons.Default.Bolt
    AchievementBadgeIconKey.HALFWAY_STAR -> Icons.Default.Star
    AchievementBadgeIconKey.DIAMOND_PEAK -> Icons.Default.Diamond
    AchievementBadgeIconKey.SUMMIT_FLAG -> Icons.Default.Flag
    AchievementBadgeIconKey.FREEDOM_CROWN -> Icons.Default.WorkspacePremium
    AchievementBadgeIconKey.LOAN_CHECK -> Icons.Default.CheckCircle
    AchievementBadgeIconKey.NO_OVERDUE_SHIELD -> Icons.Default.Verified
    AchievementBadgeIconKey.STREAK_FLAME -> Icons.Default.LocalFireDepartment
    AchievementBadgeIconKey.MULTI_TROPHY -> Icons.Default.EmojiEvents
}

/**
 * Custom Canvas metallic octagonal crest medal with tier gradients, bevel rim,
 * breathing halo glow when unlocked, and a radial progress arc when locked.
 */
@Composable
fun AchievementMetallicCrestMedal(
    tier: AchievementBadgeTier,
    iconKey: AchievementBadgeIconKey,
    isUnlocked: Boolean,
    progressFraction: Float,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val primaryColor = Color(tier.primaryColorHex)
    val secondaryColor = Color(tier.secondaryColorHex)
    val rimColor = Color(tier.rimColorHex)
    val lockedSurface = MaterialTheme.colorScheme.surfaceVariant
    val lockedOutline = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    val infiniteTransition = rememberInfiniteTransition(label = "medal_glow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.52f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "medal_glow_alpha"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "medal_progress_arc"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = this.size.minDimension * 0.45f

            if (isUnlocked) {
                // Soft ambient radial halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = glowPulse),
                            Color.Transparent
                        ),
                        center = center,
                        radius = this.size.minDimension * 0.52f
                    ),
                    radius = this.size.minDimension * 0.52f,
                    center = center
                )
            } else {
                // Radial progress track ring for locked milestones
                val ringStroke = (this.size.minDimension * 0.055f).coerceAtLeast(3f)
                val arcSize = Size(outerRadius * 2.08f, outerRadius * 2.08f)
                val topLeft = Offset(center.x - arcSize.width / 2f, center.y - arcSize.height / 2f)
                drawArc(
                    color = lockedOutline,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                )
                if (animatedProgress > 0.01f) {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.85f),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = ringStroke, cap = StrokeCap.Round)
                    )
                }
            }

            // Build octagonal metallic crest path
            val sides = 8
            val crestRadius = if (isUnlocked) outerRadius * 0.94f else outerRadius * 0.84f
            val path = Path().apply {
                for (i in 0 until sides) {
                    val angle = (2.0 * PI * i / sides) - (PI / 8.0)
                    val x = center.x + (crestRadius * cos(angle)).toFloat()
                    val y = center.y + (crestRadius * sin(angle)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }

            if (isUnlocked) {
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = listOf(rimColor, primaryColor, secondaryColor),
                        start = Offset(center.x - crestRadius, center.y - crestRadius),
                        end = Offset(center.x + crestRadius, center.y + crestRadius)
                    )
                )
                // Inner darker medallion core for high icon contrast
                val innerRadius = crestRadius * 0.78f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.85f),
                            secondaryColor.copy(alpha = 0.96f)
                        ),
                        center = Offset(center.x - innerRadius * 0.2f, center.y - innerRadius * 0.25f),
                        radius = innerRadius * 1.25f
                    ),
                    radius = innerRadius,
                    center = center
                )
                // Crisp metallic bevel rim
                drawPath(
                    path = path,
                    color = rimColor.copy(alpha = 0.9f),
                    style = Stroke(width = (this.size.minDimension * 0.035f).coerceAtLeast(1.8f))
                )
            } else {
                drawPath(
                    path = path,
                    color = lockedSurface.copy(alpha = 0.72f)
                )
                drawPath(
                    path = path,
                    color = lockedOutline,
                    style = Stroke(width = 1.6f)
                )
            }
        }

        // Center icon
        Icon(
            imageVector = resolveAchievementIcon(iconKey),
            contentDescription = null,
            tint = if (isUnlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(size * 0.40f)
        )

        // Small lock pip on bottom-end for locked medals
        if (!isUnlocked) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(size * 0.30f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "نشان قفل است",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(size * 0.17f)
                    )
                }
            }
        }
    }
}

/**
 * Interactive Dashboard & Intelligence Showcase Card for the Gamified Debt Payoff
 * Achievement Badge System.
 */
@Composable
fun DebtAchievementBadgesCard(
    report: DebtAchievementProgressReport,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onShowToast: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    var showTrophyRoom by remember { mutableStateOf(false) }
    var inspectedBadge by remember { mutableStateOf<DebtAchievementBadgeItem?>(null) }

    val rankAccent = Color(report.currentRank.accentColorHex)
    val animatedPaidFrac by animateFloatAsState(
        targetValue = (report.paidPercentageExact / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "zbb_runway_progress"
    )
    val animatedXpFrac by animateFloatAsState(
        targetValue = report.rankProgressFraction,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "rank_xp_progress"
    )

    val paidPctLabel = PersianCurrencyEngine.toPersianDigits(
        DebtAchievementBadgeEngine.formatPercentOneDecimal(report.paidPercentageExact)
    )
    val unlockedCountFa = PersianCurrencyEngine.toPersianDigits(report.unlockedCount.toString())
    val totalCountFa = PersianCurrencyEngine.toPersianDigits(report.totalCount.toString())
    val earnedXpFa = PersianCurrencyEngine.toPersianDigits(report.earnedXp.toString())
    val levelFa = PersianCurrencyEngine.toPersianDigits(report.currentRank.level.toString())

    TarazinoGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("debt_achievement_badges_card"),
        accentBorderColor = rankAccent.copy(alpha = 0.42f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Header with Rank & Trophy Room CTA
            TarazinoSectionHeader(
                title = "نشان‌های افتخار تسویه بدهی",
                subtitle = "سطح $levelFa • ${report.currentRank.titleFa}",
                icon = Icons.Default.MilitaryTech,
                accentColor = rankAccent,
                trailing = {
                    FilledTonalButton(
                        onClick = { showTrophyRoom = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = rankAccent.copy(alpha = 0.16f),
                            contentColor = rankAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_trophy_room_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "باز کردن تالار افتخارات",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "تالار ($unlockedCountFa/$totalCountFa)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            )

            // 2. Rank & XP Progress Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, rankAccent.copy(alpha = 0.22f)),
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TarazinoStatusPill(
                                text = "$earnedXpFa امتیاز XP",
                                accentColor = rankAccent
                            )
                            Text(
                                text = if (report.xpToNextRank > 0) {
                                    "${PersianCurrencyEngine.toPersianDigits(report.xpToNextRank.toString())} XP تا سطح بعدی"
                                } else {
                                    "بالاترین رتبه فتح شد!"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "تسویه کل: $paidPctLabel",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = ext.positive
                        )
                    }

                    // XP Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedXpFrac.coerceAtLeast(0.03f))
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(rankAccent.copy(alpha = 0.7f), rankAccent)
                                    )
                                )
                        )
                    }
                }
            }

            // 3. Visual Percentage Milestone Runway (10% -> 25% -> 50% -> 75% -> 90% -> 100%)
            DebtMilestonePercentageRunway(
                milestones = report.percentageMilestones,
                paidFraction = animatedPaidFrac,
                onSelectMilestone = { inspectedBadge = it }
            )

            // 4. Next Milestone Spotlight Banner
            val nextMilestone = report.nextPercentageMilestone
            if (nextMilestone != null && report.hasActiveDebtPortfolio) {
                val targetPctFa = PersianCurrencyEngine.toPersianDigits("${nextMilestone.definition.targetPercent ?: 0}٪")
                val remainingFormatted = if (privacyMasked) {
                    "•••"
                } else {
                    PersianCurrencyEngine.formatAmount(nextMilestone.remainingToUnlockToman, currencyUnit)
                }
                val nextColor = Color(nextMilestone.definition.tier.primaryColorHex)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = nextColor.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, nextColor.copy(alpha = 0.34f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { inspectedBadge = nextMilestone }
                        .testTag("next_milestone_spotlight_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AchievementMetallicCrestMedal(
                            tier = nextMilestone.definition.tier,
                            iconKey = nextMilestone.definition.iconKey,
                            isUnlocked = false,
                            progressFraction = nextMilestone.progressFraction,
                            size = 54.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "نشان بعدی: ${nextMilestone.definition.titleFa}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "فقط $remainingFormatted پرداخت تا فتح نقطه $targetPctFa (+${PersianCurrencyEngine.toPersianDigits(nextMilestone.definition.xpReward.toString())} XP)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (!report.hasActiveDebtPortfolio) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "با ثبت اولین بدهی یا وام و پرداخت اقساط، نشان‌های برنزی تا تاج آزادی ۱۰۰٪ به صورت خودکار باز می‌شوند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                // 100% Debt Free Banner!
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.positive.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = "آزادی کامل از بدهی",
                            tint = Color(AchievementBadgeTier.OBSIDIAN_CROWN.primaryColorHex),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "تبریک! تمام نقاط عطف تسویه بدهی تا ۱۰۰٪ فتح شده است.",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = ext.positive
                        )
                    }
                }
            }

            // 5. Horizontal Scrollable Ribbon of Metallic Medals
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("achievement_medals_ribbon"),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                report.badges.forEach { badge ->
                    val tierColor = Color(badge.definition.tier.primaryColorHex)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (badge.isUnlocked) {
                            tierColor.copy(alpha = 0.10f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (badge.isUnlocked) tierColor.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                        ),
                        modifier = Modifier
                            .width(96.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { inspectedBadge = badge }
                            .testTag("achievement_badge_tile_${badge.definition.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AchievementMetallicCrestMedal(
                                tier = badge.definition.tier,
                                iconKey = badge.definition.iconKey,
                                isUnlocked = badge.isUnlocked,
                                progressFraction = badge.progressFraction,
                                size = 50.dp
                            )
                            Text(
                                text = badge.definition.titleFa,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (badge.isUnlocked) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.5.sp
                                ),
                                color = if (badge.isUnlocked) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.height(30.dp)
                            )
                            Text(
                                text = if (badge.isUnlocked) {
                                    "✓ ${badge.definition.tier.labelFa}"
                                } else {
                                    PersianCurrencyEngine.toPersianDigits(badge.progressLabelFa)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = if (badge.isUnlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTrophyRoom) {
        DebtAchievementTrophyRoomModal(
            report = report,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { showTrophyRoom = false },
            onShowToast = onShowToast
        )
    }

    inspectedBadge?.let { badge ->
        DebtAchievementBadgeDetailDialog(
            badge = badge,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { inspectedBadge = null }
        )
    }
}

@Composable
private fun DebtMilestonePercentageRunway(
    milestones: List<DebtAchievementBadgeItem>,
    paidFraction: Float,
    onSelectMilestone: (DebtAchievementBadgeItem) -> Unit
) {
    val ext = LocalTarazinoColors.current
    // Show key runway checkpoints (10%, 25%, 50%, 75%, 90%, 100%)
    val checkpoints = remember(milestones) {
        milestones.filter { it.definition.targetPercent in setOf(10, 25, 50, 75, 90, 100) }
    }
    if (checkpoints.isEmpty()) return

    val trackBg = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val trackFillStart = ext.positive
    val trackFillEnd = Color(AchievementBadgeTier.GOLD.primaryColorHex)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .padding(horizontal = 10.dp)
            ) {
                val trackH = 6.dp.toPx()
                val y = (size.height - trackH) / 2f
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(0f, y),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                val fillW = (size.width * paidFraction.coerceIn(0f, 1f)).coerceAtLeast(0f)
                if (fillW > 0f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(trackFillStart, trackFillEnd)),
                        topLeft = Offset(0f, y),
                        size = Size(fillW, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            checkpoints.forEach { item ->
                val pct = item.definition.targetPercent ?: 0
                val tierColor = Color(item.definition.tier.primaryColorHex)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectMilestone(item) }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(
                                if (item.isUnlocked) tierColor
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.isUnlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
                            contentDescription = "نقطه عطف ${pct} درصد",
                            tint = if (item.isUnlocked) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = PersianCurrencyEngine.toPersianDigits("${pct}٪"),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (item.isUnlocked) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = if (item.isUnlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
