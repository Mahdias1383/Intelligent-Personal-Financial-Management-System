package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.PersianCurrencyEngine
import com.example.domain.DailyFinancialNewsFeed
import com.example.domain.DailyFinancialNewsItem
import com.example.domain.DailyFinancialNewsTopic
import com.example.domain.DailyFinancialNewsUserContext
import com.example.domain.FinancialNewsItemType
import com.example.domain.GroundedSearchSource
import com.example.ui.DailyFinancialNewsFeedViewModel
import com.example.ui.DailyFinancialNewsUiState
import com.example.ui.theme.LocalTarazinoColors

/**
 * Simple, high-craft Dashboard card feed displaying daily financial news & personal finance tips
 * pulled live via **Google Search Grounding** (Firebase AI Logic + `Tool.googleSearch()`).
 *
 * Includes topic filter chips, personal finance takeaway highlights on every card, manual live
 * refresh, transparent loading/error states, and clickable Google Search source citations.
 */
@Composable
fun DailyFinancialNewsFeedCard(
    userContext: DailyFinancialNewsUserContext,
    modifier: Modifier = Modifier,
    newsViewModel: DailyFinancialNewsFeedViewModel = viewModel()
) {
    val ext = LocalTarazinoColors.current
    val context = LocalContext.current
    val selectedTopic by newsViewModel.selectedTopic.collectAsStateWithLifecycle()
    val uiState by newsViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        newsViewModel.ensureInitialLoaded(userContext)
    }

    val openExternalUrl: (String) -> Unit = remember(context) {
        { url ->
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    val headerGradient = Brush.linearGradient(
        colors = listOf(
            ext.info.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            MaterialTheme.colorScheme.surfaceContainerLow
        )
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_daily_financial_news_feed_card"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, ext.info.copy(alpha = 0.28f)),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerGradient)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header with Google Search badge & Refresh trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(ext.info.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Newspaper,
                            contentDescription = "اخبار و نکات مالی روز",
                            tint = ext.info,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اخبار و نکات مالی روز",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = ext.info,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "مبتنی بر جستجوی زنده گوگل (Google Search)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { newsViewModel.refreshCurrentTopic(userContext) },
                    enabled = uiState !is DailyFinancialNewsUiState.Loading,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("daily_news_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "به‌روزرسانی اخبار مالی از گوگل",
                        tint = ext.info
                    )
                }
            }

            // 2. Topic Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyFinancialNewsTopic.entries.forEach { topic ->
                    val isSelected = selectedTopic == topic
                    FilterChip(
                        selected = isSelected,
                        onClick = { newsViewModel.selectTopic(topic, userContext) },
                        label = {
                            Text(
                                text = topic.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.info.copy(alpha = 0.18f),
                            selectedLabelColor = ext.info
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("daily_news_topic_${topic.name.lowercase()}")
                    )
                }
            }

            // 3. Feed Content State (Loading / Error / Success)
            AnimatedContent(
                targetState = uiState,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "daily_financial_news_state"
            ) { state ->
                when (state) {
                    DailyFinancialNewsUiState.Idle,
                    is DailyFinancialNewsUiState.Loading -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_news_loading_state"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = ext.info
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "در حال جستجو در گوگل برای اخبار و نکات مالی امروز...",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "موضوع: ${selectedTopic.labelFa}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    is DailyFinancialNewsUiState.Error -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_news_error_state"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "دریافت فید خبری از گوگل ناموفق بود",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = state.messageFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { newsViewModel.refreshCurrentTopic(userContext) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("daily_news_retry_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تلاش مجدد", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    is DailyFinancialNewsUiState.Success -> {
                        DailyNewsSuccessFeedBody(
                            feed = state.feed,
                            infoAccent = ext.info,
                            positiveAccent = ext.positive,
                            warningAccent = ext.warning,
                            onOpenSourceUrl = openExternalUrl
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyNewsSuccessFeedBody(
    feed: DailyFinancialNewsFeed,
    infoAccent: Color,
    positiveAccent: Color,
    warningAccent: Color,
    onOpenSourceUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_news_success_feed"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Freshness & date status strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dateFa = PersianCurrencyEngine.toPersianDigits(feed.fetchedDateJalali)
            val timeFa = PersianCurrencyEngine.toPersianDigits(feed.fetchedTimeDisplay)
            Text(
                text = if (feed.fromDailyCache) {
                    "به‌روزرسانی امروز $dateFa • ذخیره روزانه"
                } else {
                    "به‌روزرسانی زنده گوگل • $dateFa ($timeFa)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${PersianCurrencyEngine.toPersianDigits(feed.items.size.toString())} مورد",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = infoAccent
            )
        }

        // Feed Cards
        feed.items.forEach { item ->
            DailyFinancialNewsItemCard(
                item = item,
                infoAccent = infoAccent,
                positiveAccent = positiveAccent,
                warningAccent = warningAccent,
                onOpenSourceUrl = onOpenSourceUrl
            )
        }

        // Grounded Google Search Sources Attribution Strip (Required for Google Search Grounding transparency)
        if (feed.sources.isNotEmpty() || feed.searchQueries.isNotEmpty()) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                thickness = 0.75.dp
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (feed.sources.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = infoAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "منابع تاییدشده جستجوی گوگل:",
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
                        feed.sources.forEachIndexed { idx, source ->
                            GroundedSourceChip(
                                source = source,
                                accentColor = infoAccent,
                                index = idx,
                                onClick = { onOpenSourceUrl(source.url) }
                            )
                        }
                    }
                }

                if (feed.searchQueries.isNotEmpty()) {
                    Text(
                        text = "عبارات جستجو: ${feed.searchQueries.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyFinancialNewsItemCard(
    item: DailyFinancialNewsItem,
    infoAccent: Color,
    positiveAccent: Color,
    warningAccent: Color,
    onOpenSourceUrl: (String) -> Unit
) {
    val isTip = item.itemType == FinancialNewsItemType.TIP
    val badgeAccent = if (isTip) positiveAccent else infoAccent

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (item.sourceUrl != null) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenSourceUrl(item.sourceUrl) }
                } else {
                    Modifier
                }
            )
            .testTag("daily_news_item_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Top badges row: Type + Category + Source Link
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeAccent.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(badgeAccent)
                            )
                            Text(
                                text = item.itemType.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeAccent
                            )
                        }
                    }

                    Text(
                        text = item.categoryTagFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.sourceName.isNotBlank() || item.sourceUrl != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = item.sourceName.ifBlank { "مشاهده منبع" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = infoAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.sourceUrl != null) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "باز کردن منبع خبر",
                                tint = infoAccent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            // Title & Summary
            Text(
                text = item.titleFa,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = item.summaryFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Personal finance takeaway callout
            if (item.personalFinanceTakeawayFa.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = warningAccent.copy(alpha = 0.09f),
                    border = BorderStroke(0.5.dp, warningAccent.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = warningAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = item.personalFinanceTakeawayFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroundedSourceChip(
    source: GroundedSearchSource,
    accentColor: Color,
    index: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("daily_news_source_chip_$index"),
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = source.domain.ifBlank { source.title },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "باز کردن منبع ${source.title}",
                tint = accentColor,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}
