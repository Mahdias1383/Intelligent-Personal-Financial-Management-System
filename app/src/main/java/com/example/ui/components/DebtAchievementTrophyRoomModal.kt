package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.AchievementBadgeFilter
import com.example.domain.DebtAchievementBadgeEngine
import com.example.domain.DebtAchievementBadgeItem
import com.example.domain.DebtAchievementProgressReport
import com.example.ui.theme.LocalTarazinoColors

/**
 * Full-Screen Gamified Trophy Room Modal listing all debt-percentage milestone badges
 * and mastery discipline badges with filter chips, XP rank header, and copyable passport.
 */
@Composable
fun DebtAchievementTrophyRoomModal(
    report: DebtAchievementProgressReport,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit,
    onShowToast: ((String) -> Unit)? = null
) {
    val ext = LocalTarazinoColors.current
    val clipboard = LocalClipboardManager.current
    var activeFilter by remember { mutableStateOf(AchievementBadgeFilter.ALL) }
    var inspectedBadge by remember { mutableStateOf<DebtAchievementBadgeItem?>(null) }

    val filteredBadges = remember(report, activeFilter) {
        DebtAchievementBadgeEngine.filterBadges(report, activeFilter)
    }
    val rankAccent = Color(report.currentRank.accentColorHex)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("achievement_trophy_room_modal"),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("trophy_room_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "بستن تالار افتخارات"
                                )
                            }
                            Column {
                                Text(
                                    text = "تالار افتخارات و نشان‌های بدهی",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(report.unlockedCount.toString())} از ${PersianCurrencyEngine.toPersianDigits(report.totalCount.toString())} نشان بازشده • ${PersianCurrencyEngine.toPersianDigits(report.earnedXp.toString())} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val summary = buildShareableAchievementPassport(report)
                                clipboard.setText(AnnotatedString(summary))
                                onShowToast?.invoke("گذرنامه افتخارات تسویه بدهی در حافظه کپی شد.")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("trophy_room_copy_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "کپی خلاصه افتخارات",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 156.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Hero Rank & Progress Summary
                            item(span = { GridItemSpan(maxLineSpan) }, key = "trophy_hero_banner") {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = rankAccent.copy(alpha = 0.12f),
                                    border = BorderStroke(1.2.dp, rankAccent.copy(alpha = 0.42f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(
                                                            Brush.linearGradient(
                                                                listOf(rankAccent, rankAccent.copy(alpha = 0.55f))
                                                            )
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.MilitaryTech,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = report.currentRank.titleFa,
                                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                                                    )
                                                    Text(
                                                        text = "سطح ${PersianCurrencyEngine.toPersianDigits(report.currentRank.level.toString())} از ۸ • تسویه کل ${PersianCurrencyEngine.toPersianDigits(DebtAchievementBadgeEngine.formatPercentOneDecimal(report.paidPercentageExact))}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            TarazinoStatusPill(
                                                text = "${PersianCurrencyEngine.toPersianDigits(report.earnedXp.toString())} XP",
                                                accentColor = rankAccent
                                            )
                                        }

                                        LinearProgressIndicator(
                                            progress = { report.rankProgressFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = rankAccent,
                                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                                            strokeCap = StrokeCap.Round
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "اقساط پرداخت‌شده: ${PersianCurrencyEngine.toPersianDigits(report.paidInstallmentsCount.toString())}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "پرونده‌های بسته‌شده: ${PersianCurrencyEngine.toPersianDigits(report.fullyClearedLoansCount.toString())} از ${PersianCurrencyEngine.toPersianDigits(report.totalDebtLoansCount.toString())}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.positive,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            // Filter Chips Strip
                            item(span = { GridItemSpan(maxLineSpan) }, key = "trophy_filter_chips") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AchievementBadgeFilter.entries.forEach { filter ->
                                        val selected = activeFilter == filter
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { activeFilter = filter }
                                                .testTag("trophy_filter_${filter.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = filter.labelFa,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Empty filtered state
                            if (filteredBadges.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "trophy_empty") {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "در این فیلتر نشانی یافت نشد. با ادامه پرداخت اقساط، نشان‌های بیشتری باز می‌شوند!",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(24.dp)
                                        )
                                    }
                                }
                            }

                            // 2-column Responsive Metallic Badge Vault Cards
                            items(filteredBadges, key = { it.definition.id }) { badge ->
                                val tierColor = Color(badge.definition.tier.primaryColorHex)
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (badge.isUnlocked) {
                                        tierColor.copy(alpha = 0.11f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (badge.isUnlocked) tierColor.copy(alpha = 0.48f)
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.20f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { inspectedBadge = badge }
                                        .testTag("trophy_grid_badge_${badge.definition.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TarazinoStatusPill(
                                                text = badge.definition.tier.labelFa,
                                                accentColor = if (badge.isUnlocked) tierColor
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "+${PersianCurrencyEngine.toPersianDigits(badge.definition.xpReward.toString())} XP",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = if (badge.isUnlocked) tierColor
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        AchievementMetallicCrestMedal(
                                            tier = badge.definition.tier,
                                            iconKey = badge.definition.iconKey,
                                            isUnlocked = badge.isUnlocked,
                                            progressFraction = badge.progressFraction,
                                            size = 70.dp
                                        )

                                        Text(
                                            text = badge.definition.titleFa,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Text(
                                            text = badge.definition.subtitleFa,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.height(34.dp)
                                        )

                                        LinearProgressIndicator(
                                            progress = { badge.progressFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = if (badge.isUnlocked) tierColor
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                                            strokeCap = StrokeCap.Round
                                        )

                                        Text(
                                            text = if (badge.isUnlocked && !badge.unlockedDateJalali.isNullOrBlank()) {
                                                "بازشده در ${PersianCurrencyEngine.toPersianDigits(badge.unlockedDateJalali)}"
                                            } else if (!badge.isUnlocked && badge.remainingToUnlockToman > 0L) {
                                                val remText = formatCompactPersianToman(
                                                    amountToman = badge.remainingToUnlockToman,
                                                    privacyMasked = privacyMasked
                                                )
                                                "$remText تا باز شدن"
                                            } else {
                                                PersianCurrencyEngine.toPersianDigits(badge.progressLabelFa)
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = if (badge.isUnlocked) ext.positive
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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

    inspectedBadge?.let { badge ->
        DebtAchievementBadgeDetailDialog(
            badge = badge,
            currencyUnit = currencyUnit,
            privacyMasked = privacyMasked,
            onDismiss = { inspectedBadge = null }
        )
    }
}

/**
 * Compact detail dialog when tapping any locked or unlocked badge.
 */
@Composable
fun DebtAchievementBadgeDetailDialog(
    badge: DebtAchievementBadgeItem,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val tierColor = Color(badge.definition.tier.primaryColorHex)

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("بستن")
            }
        },
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AchievementMetallicCrestMedal(
                    tier = badge.definition.tier,
                    iconKey = badge.definition.iconKey,
                    isUnlocked = badge.isUnlocked,
                    progressFraction = badge.progressFraction,
                    size = 82.dp
                )
                Text(
                    text = badge.definition.titleFa,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TarazinoStatusPill(
                        text = badge.definition.tier.labelFa,
                        accentColor = tierColor
                    )
                    TarazinoStatusPill(
                        text = "+${PersianCurrencyEngine.toPersianDigits(badge.definition.xpReward.toString())} XP",
                        accentColor = ext.positive
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (badge.isUnlocked) badge.definition.celebrationMessageFa
                    else badge.definition.subtitleFa,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (badge.isUnlocked) {
                    val dateFa = badge.unlockedDateJalali?.let {
                        PersianCurrencyEngine.toPersianDigits(it)
                    } ?: "ثبت شده"
                    Text(
                        text = "وضعیت: بازشده ✓ • تاریخ دریافت: $dateFa",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = ext.positive
                    )
                } else {
                    Text(
                        text = "پیشرفت فعلی: ${PersianCurrencyEngine.toPersianDigits(badge.progressLabelFa)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (badge.remainingToUnlockToman > 0L) {
                        val remStr = if (privacyMasked) "•••"
                        else PersianCurrencyEngine.formatAmount(badge.remainingToUnlockToman, currencyUnit)
                        Text(
                            text = "مبلغ باقی‌مانده تا باز شدن این نشان: $remStr",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    )
}

/**
 * Celebratory Milestone Unlock Dialog shown automatically when a payment unlocks a new badge.
 */
@Composable
fun DebtAchievementUnlockCelebrationDialog(
    badge: DebtAchievementBadgeItem,
    rankTitleFa: String,
    rankLevel: Int,
    onDismiss: () -> Unit
) {
    val tierColor = Color(badge.definition.tier.primaryColorHex)
    var revealed by remember(badge.definition.id) { mutableStateOf(false) }
    LaunchedEffect(badge.definition.id) {
        revealed = true
    }
    val medalScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.45f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "celebration_medal_scale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            // 60fps celebratory confetti burst
            TarazinoCelebrationConfettiBurst(triggerKey = "badge_unlock_${badge.definition.id}")

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, tierColor.copy(alpha = 0.65f)),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 380.dp)
                        .clickable(enabled = false) {}
                        .testTag("achievement_unlock_celebration_dialog")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarazinoStatusPill(
                            text = "نشان افتخار جدید باز شد!",
                            accentColor = tierColor
                        )

                        AchievementMetallicCrestMedal(
                            tier = badge.definition.tier,
                            iconKey = badge.definition.iconKey,
                            isUnlocked = true,
                            progressFraction = 1f,
                            size = 104.dp,
                            modifier = Modifier.graphicsLayer {
                                scaleX = medalScale
                                scaleY = medalScale
                            }
                        )

                        Text(
                            text = badge.definition.titleFa,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = badge.definition.celebrationMessageFa,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TarazinoStatusPill(
                                text = "+${PersianCurrencyEngine.toPersianDigits(badge.definition.xpReward.toString())} XP",
                                accentColor = tierColor
                            )
                            TarazinoStatusPill(
                                text = "سطح ${PersianCurrencyEngine.toPersianDigits(rankLevel.toString())} • $rankTitleFa",
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tierColor,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("celebration_continue_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "عالی! ادامه مسیر آزادی از بدهی",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildShareableAchievementPassport(report: DebtAchievementProgressReport): String {
    val pct = PersianCurrencyEngine.toPersianDigits(
        DebtAchievementBadgeEngine.formatPercentOneDecimal(report.paidPercentageExact)
    )
    val unlockedTitles = report.badges
        .filter { it.isUnlocked }
        .joinToString(separator = "\n") { "• ${it.definition.titleFa} (${it.definition.tier.labelFa})" }
        .ifBlank { "• هنوز نشانی باز نشده است" }

    return buildString {
        appendLine("🏆 گذرنامه افتخارات تسویه بدهی — ترازینو")
        appendLine("رتبه فعلی: ${report.currentRank.titleFa} (سطح ${PersianCurrencyEngine.toPersianDigits(report.currentRank.level.toString())})")
        appendLine("درصد کل تسویه بدهی: $pct")
        appendLine("امتیاز کل: ${PersianCurrencyEngine.toPersianDigits(report.earnedXp.toString())} XP")
        appendLine("نشان‌های دریافت‌شده (${PersianCurrencyEngine.toPersianDigits(report.unlockedCount.toString())} از ${PersianCurrencyEngine.toPersianDigits(report.totalCount.toString())}):")
        append(unlockedTitles)
    }
}
