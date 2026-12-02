package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.TagFilterMatchMode
import com.example.domain.TagSpendingBreakdownRow
import com.example.domain.TaggableTransactionItem
import com.example.domain.TransactionCustomTagEngine
import com.example.domain.TransactionLabelTag
import com.example.domain.TransactionTagSourceType
import com.example.ui.TarazinoUiState
import com.example.ui.components.FormattedMoneyText
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.TarazinoStatusPill
import com.example.ui.components.tarazinoAmbientBackdrop
import com.example.ui.theme.LocalTarazinoColors

/**
 * Full-screen **Transaction Custom Labels/Tags & Tag-Filtered Spending Report Studio**.
 *
 * Enables users to:
 * 1. Create and manage custom labels/tags (e.g., Business, Personal, Emergency, Family, Tax, or custom names)
 * 2. Assign one or more tags to any individual transaction across installments, ledger entries,
 *    budget categories, recurring bills, foreign-currency transactions, and calendar events
 * 3. Filter spending reports live by single/multiple tags (OR / AND / Untagged) and source type
 * 4. Inspect tag-by-tag spending breakdown charts and export the tag-filtered report to CSV
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionTagsSpendingReportScreen(
    uiState: TarazinoUiState,
    onCreateCustomTag: (name: String, colorHex: Long) -> TransactionLabelTag?,
    onDeleteCustomTag: (tagId: String) -> Unit,
    onSetTransactionTags: (transactionKey: String, tagIds: List<String>) -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val ext = LocalTarazinoColors.current
    val unit = uiState.preferences.currencyUnit
    val masked = uiState.preferences.privacyMaskEnabled
    val tagState = uiState.transactionTagState

    var selectedTagIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var matchMode by remember { mutableStateOf(TagFilterMatchMode.ANY_TAG) }
    var selectedSourceFilter by remember { mutableStateOf<TransactionTagSourceType?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var showCreateTagDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TaggableTransactionItem?>(null) }

    val allTransactions = remember(
        uiState.obligations,
        uiState.installments,
        uiState.subRecords,
        uiState.counterparties,
        uiState.budgetCategories,
        uiState.recurringBills,
        uiState.recordedForeignTransactions,
        uiState.events,
        tagState
    ) {
        TransactionCustomTagEngine.buildTaggableTransactions(
            obligations = uiState.obligations,
            installments = uiState.installments,
            subRecords = uiState.subRecords,
            counterparties = uiState.counterparties,
            budgetCategories = uiState.budgetCategories,
            recurringBills = uiState.recurringBills,
            foreignTransactions = uiState.recordedForeignTransactions,
            events = uiState.events,
            tagState = tagState
        )
    }

    val report = remember(
        allTransactions,
        tagState,
        selectedTagIds,
        matchMode,
        selectedSourceFilter,
        searchQuery
    ) {
        TransactionCustomTagEngine.buildTagFilteredSpendingReport(
            transactions = allTransactions,
            tagState = tagState,
            selectedTagIds = selectedTagIds,
            matchMode = matchMode,
            sourceFilter = selectedSourceFilter,
            searchQuery = searchQuery
        )
    }

    val csvDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csvContent = TransactionCustomTagEngine.exportFilteredReportToCsv(
                    report = report,
                    currencyUnit = unit
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csvContent.toByteArray(Charsets.UTF_8))
                }
                onShowToast("گزارش CSV فیلترشده بر اساس برچسب با موفقیت ذخیره شد.")
            }.onFailure {
                onShowToast("خطا در ذخیره فایل CSV گزارش.")
            }
        }
    }

    val activeAccent = if (selectedTagIds.size == 1 && matchMode != TagFilterMatchMode.UNTAGGED_ONLY) {
        val single = tagState.tags.firstOrNull { it.id == selectedTagIds.first() }
        if (single != null) Color(single.colorHex) else MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .tarazinoAmbientBackdrop(
                backgroundColor = MaterialTheme.colorScheme.background,
                auroraPrimary = ext.auroraPrimary,
                auroraSecondary = ext.auroraSecondary,
                auroraTertiary = ext.auroraTertiary
            )
            .testTag("transaction_tags_spending_report_screen")
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tx_tags_screen_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "بازگشت",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "برچسب‌گذاری و گزارش هزینه‌ها",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "اختصاص برچسب‌های سفارشی به تراکنش‌ها و فیلتر گزارش",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { showCreateTagDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tx_tags_create_new_tag_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "ساخت برچسب جدید",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "برچسب جدید",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .testTag("tx_tags_lazy_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Tag Filter & Match Mode Control Card
                    item(key = "tx_tags_filter_card") {
                        TarazinoGlassCard(
                            cornerRadius = 22.dp,
                            accentBorderColor = activeAccent
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(15.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FilterList,
                                            contentDescription = null,
                                            tint = activeAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "فیلتر گزارش با برچسب‌های سفارشی",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    if (selectedTagIds.isNotEmpty() || matchMode == TagFilterMatchMode.UNTAGGED_ONLY) {
                                        TextButton(
                                            onClick = {
                                                selectedTagIds = emptySet()
                                                matchMode = TagFilterMatchMode.ANY_TAG
                                            },
                                            modifier = Modifier.testTag("tx_tags_clear_filter_btn")
                                        ) {
                                            Text(
                                                text = "پاک کردن فیلتر",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.danger
                                            )
                                        }
                                    }
                                }

                                // FlowRow of All Preset + Custom Labels
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // "All" Chip
                                    val isAll = selectedTagIds.isEmpty() && matchMode != TagFilterMatchMode.UNTAGGED_ONLY
                                    SelectableTagFilterPill(
                                        label = "همه (${PersianCurrencyEngine.toPersianDigits(report.allTransactionsCount.toString())})",
                                        color = MaterialTheme.colorScheme.primary,
                                        selected = isAll,
                                        canDelete = false,
                                        onClick = {
                                            selectedTagIds = emptySet()
                                            matchMode = TagFilterMatchMode.ANY_TAG
                                        },
                                        onDelete = {},
                                        testTagName = "tx_tags_filter_all"
                                    )

                                    // "Untagged" Chip
                                    val isUntagged = matchMode == TagFilterMatchMode.UNTAGGED_ONLY
                                    SelectableTagFilterPill(
                                        label = "بدون برچسب (${PersianCurrencyEngine.toPersianDigits(report.untaggedTransactionsCount.toString())})",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        selected = isUntagged,
                                        canDelete = false,
                                        onClick = {
                                            if (isUntagged) {
                                                matchMode = TagFilterMatchMode.ANY_TAG
                                            } else {
                                                selectedTagIds = emptySet()
                                                matchMode = TagFilterMatchMode.UNTAGGED_ONLY
                                            }
                                        },
                                        onDelete = {},
                                        testTagName = "tx_tags_filter_untagged"
                                    )

                                    // Every Preset & Custom Tag
                                    tagState.tags.forEach { tag ->
                                        val isSelected = matchMode != TagFilterMatchMode.UNTAGGED_ONLY && tag.id in selectedTagIds
                                        val count = report.tagBreakdowns.firstOrNull { it.tag.id == tag.id }?.transactionCount ?: 0
                                        val displayLabel = if (count > 0) {
                                            "${tag.nameFa} (${PersianCurrencyEngine.toPersianDigits(count.toString())})"
                                        } else {
                                            tag.nameFa
                                        }
                                        SelectableTagFilterPill(
                                            label = displayLabel,
                                            color = Color(tag.colorHex),
                                            selected = isSelected,
                                            canDelete = !tag.isPreset,
                                            onClick = {
                                                if (matchMode == TagFilterMatchMode.UNTAGGED_ONLY) {
                                                    matchMode = TagFilterMatchMode.ANY_TAG
                                                }
                                                selectedTagIds = if (tag.id in selectedTagIds) {
                                                    selectedTagIds - tag.id
                                                } else {
                                                    selectedTagIds + tag.id
                                                }
                                            },
                                            onDelete = {
                                                selectedTagIds = selectedTagIds - tag.id
                                                onDeleteCustomTag(tag.id)
                                            },
                                            testTagName = "tx_tags_filter_tag_${tag.id}"
                                        )
                                    }
                                }

                                // Multi-Tag Match Mode Toggle (visible when 2+ tags selected)
                                AnimatedVisibility(visible = selectedTagIds.size >= 2 && matchMode != TagFilterMatchMode.UNTAGGED_ONLY) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "شرط تطبیق چند برچسب:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        listOf(TagFilterMatchMode.ANY_TAG, TagFilterMatchMode.ALL_TAGS).forEach { mode ->
                                            val active = matchMode == mode
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (active) activeAccent.copy(alpha = 0.20f) else ext.elevatedSurface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (active) activeAccent else ext.cardBorderTop
                                                ),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { matchMode = mode }
                                                    .testTag("tx_tags_match_mode_${mode.name.lowercase()}")
                                            ) {
                                                Text(
                                                    text = mode.labelFa,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                                    color = if (active) activeAccent else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Filtered Spending Report KPI Summary & CSV Export Card
                    item(key = "tx_tags_kpi_summary_card") {
                        TarazinoGlassCard(
                            cornerRadius = 22.dp,
                            accentBorderColor = activeAccent
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val filterHeadline = when {
                                            matchMode == TagFilterMatchMode.UNTAGGED_ONLY -> "هزینه‌های بدون برچسب"
                                            selectedTagIds.isEmpty() -> "گزارش کل هزینه‌ها"
                                            else -> "گزارش فیلترشده: ${
                                                tagState.tags.filter { it.id in selectedTagIds }
                                                    .joinToString("، ") { it.nameFa }
                                            }"
                                        }
                                        Text(
                                            text = filterHeadline,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = activeAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        FormattedMoneyText(
                                            amountToman = report.filteredTotalSpendingToman,
                                            unit = unit,
                                            privacyMasked = masked,
                                            style = MaterialTheme.typography.headlineSmall,
                                            numberColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    TarazinoStatusPill(
                                        text = "${PersianCurrencyEngine.toPersianDigits(report.filteredShareOfAllSpendingPercent.toString())}٪ از کل",
                                        accentColor = activeAccent
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MetricSubBox(
                                        title = "پرداخت‌شده",
                                        amountToman = report.filteredPaidAmountToman,
                                        unit = unit,
                                        masked = masked,
                                        accent = ext.positive,
                                        modifier = Modifier.weight(1f)
                                    )
                                    MetricSubBox(
                                        title = "مانده در جریان",
                                        amountToman = report.filteredRemainingAmountToman,
                                        unit = unit,
                                        masked = masked,
                                        accent = ext.warning,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ext.elevatedSurface.copy(alpha = 0.72f),
                                        border = BorderStroke(0.8.dp, ext.cardBorderTop),
                                        modifier = Modifier.weight(0.85f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "تعداد تراکنش",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${PersianCurrencyEngine.toPersianDigits(report.filteredTransactions.size.toString())} مورد",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        val stamp = JalaliCalendarEngine.todayJalali().replace("/", "-")
                                        csvDocumentLauncher.launch("Tarazino_Tagged_Spending_$stamp.csv")
                                    },
                                    enabled = report.filteredTransactions.isNotEmpty(),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tx_tags_export_filtered_csv_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        tint = activeAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "ذخیره فایل CSV گزارش فیلترشده (${PersianCurrencyEngine.toPersianDigits(report.filteredTransactions.size.toString())} تراکنش)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = activeAccent
                                    )
                                }
                            }
                        }
                    }

                    // 3. Tag Spending Distribution Chart Card
                    item(key = "tx_tags_distribution_card") {
                        TagSpendingDistributionCard(
                            breakdowns = report.tagBreakdowns,
                            selectedTagIds = selectedTagIds,
                            untaggedSpendingToman = report.untaggedSpendingToman,
                            untaggedCount = report.untaggedTransactionsCount,
                            totalSpendingToman = report.allTransactionsTotalSpendingToman,
                            unit = unit,
                            masked = masked,
                            onTapTag = { tagId ->
                                matchMode = TagFilterMatchMode.ANY_TAG
                                selectedTagIds = if (tagId in selectedTagIds) {
                                    selectedTagIds - tagId
                                } else {
                                    selectedTagIds + tagId
                                }
                            }
                        )
                    }

                    // 4. Search & Transaction Source Filter Header
                    item(key = "tx_tags_search_and_source_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                placeholder = {
                                    Text("جستجو در تراکنش‌ها یا نام برچسب (مثلاً کسب‌وکار، اضطراری...)")
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "جستجو"
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotBlank()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "پاک کردن جستجو"
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tx_tags_search_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SourceFilterChip(
                                    label = "همه منابع",
                                    selected = selectedSourceFilter == null,
                                    accent = MaterialTheme.colorScheme.primary,
                                    onClick = { selectedSourceFilter = null }
                                )
                                TransactionTagSourceType.entries.forEach { src ->
                                    SourceFilterChip(
                                        label = src.labelFa,
                                        selected = selectedSourceFilter == src,
                                        accent = Color(src.colorHex),
                                        onClick = {
                                            selectedSourceFilter = if (selectedSourceFilter == src) null else src
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 5. Filtered Individual Transactions List
                    if (report.filteredTransactions.isEmpty()) {
                        item(key = "tx_tags_empty_state") {
                            TarazinoGlassCard(cornerRadius = 20.dp) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalOffer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "تراکنشی با این فیلتر یافت نشد",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "برای مشاهده همه تراکنش‌ها و اختصاص برچسب جدید، فیلتر برچسب یا جستجو را پاک کنید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = report.filteredTransactions,
                            key = { it.transactionKey }
                        ) { tx ->
                            TaggableTransactionRowCard(
                                item = tx,
                                unit = unit,
                                masked = masked,
                                onEditTags = { editingTransaction = tx }
                            )
                        }
                    }
                }
            }
        }
    }

    // Create Custom Tag Dialog
    if (showCreateTagDialog) {
        CreateCustomTagDialog(
            onDismiss = { showCreateTagDialog = false },
            onConfirmCreate = { name, colorHex ->
                val created = onCreateCustomTag(name, colorHex)
                if (created != null) {
                    showCreateTagDialog = false
                } else {
                    onShowToast("نام برچسب نامعتبر یا تکراری است.")
                }
            }
        )
    }

    // Assign / Edit Tags for Individual Transaction Dialog
    editingTransaction?.let { targetTx ->
        AssignTagsToTransactionDialog(
            transaction = targetTx,
            allTags = tagState.tags,
            unit = unit,
            masked = masked,
            onCreateQuickTag = { name, colorHex ->
                onCreateCustomTag(name, colorHex)
            },
            onSaveTags = { chosenIds ->
                onSetTransactionTags(targetTx.transactionKey, chosenIds)
                editingTransaction = null
            },
            onDismiss = { editingTransaction = null }
        )
    }
}

@Composable
private fun SelectableTagFilterPill(
    label: String,
    color: Color,
    selected: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    testTagName: String
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) color.copy(alpha = 0.22f) else ext.elevatedSurface.copy(alpha = 0.72f),
        border = BorderStroke(
            if (selected) 1.4.dp else 0.85.dp,
            if (selected) color else ext.cardBorderTop
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) color else MaterialTheme.colorScheme.onSurface
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (canDelete) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "حذف برچسب سفارشی",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(15.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete)
                )
            }
        }
    }
}

@Composable
private fun MetricSubBox(
    title: String,
    amountToman: Long,
    unit: CurrencyUnit,
    masked: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ext.elevatedSurface.copy(alpha = 0.72f),
        border = BorderStroke(0.8.dp, ext.cardBorderTop),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            FormattedMoneyText(
                amountToman = amountToman,
                unit = unit,
                privacyMasked = masked,
                style = MaterialTheme.typography.labelLarge,
                numberColor = accent,
                minFontSize = 9.sp
            )
        }
    }
}

@Composable
private fun TagSpendingDistributionCard(
    breakdowns: List<TagSpendingBreakdownRow>,
    selectedTagIds: Set<String>,
    untaggedSpendingToman: Long,
    untaggedCount: Int,
    totalSpendingToman: Long,
    unit: CurrencyUnit,
    masked: Boolean,
    onTapTag: (String) -> Unit
) {
    val ext = LocalTarazinoColors.current
    val activeRows = breakdowns.filter { it.transactionCount > 0 }

    TarazinoGlassCard(cornerRadius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarazinoSectionHeader(
                title = "نمودار توزیع هزینه‌ها به تفکیک برچسب",
                subtitle = "برای فیلتر سریع گزارش، روی هر ردیف برچسب ضربه بزنید",
                icon = Icons.Default.BarChart,
                accentColor = MaterialTheme.colorScheme.secondary
            )

            if (activeRows.isEmpty()) {
                Text(
                    text = "هنوز برچسبی به تراکنش‌ها اختصاص داده نشده است. از لیست پایین روی «برچسب‌ها» بزنید تا سهم هر برچسب (مثل کسب‌وکار، شخصی یا اضطراری) در اینجا ترسیم شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val maxSpending = activeRows.maxOf { it.totalSpendingToman }.coerceAtLeast(1L)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    activeRows.forEach { row ->
                        val barColor = Color(row.tag.colorHex)
                        val isFocused = row.tag.id in selectedTagIds
                        val fraction = (row.totalSpendingToman.toFloat() / maxSpending.toFloat()).coerceIn(0.05f, 1f)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isFocused) barColor.copy(alpha = 0.14f) else ext.elevatedSurface.copy(alpha = 0.55f),
                            border = BorderStroke(
                                if (isFocused) 1.2.dp else 0.75.dp,
                                if (isFocused) barColor else ext.cardBorderTop
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onTapTag(row.tag.id) }
                                .testTag("tx_tags_breakdown_bar_${row.tag.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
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
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(barColor)
                                        )
                                        Text(
                                            text = row.tag.nameFa,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "(${PersianCurrencyEngine.toPersianDigits(row.transactionCount.toString())} مورد • ${
                                                PersianCurrencyEngine.toPersianDigits(row.sharePercent.toString())
                                            }٪)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    FormattedMoneyText(
                                        amountToman = row.totalSpendingToman,
                                        unit = unit,
                                        privacyMasked = masked,
                                        style = MaterialTheme.typography.labelLarge,
                                        numberColor = barColor,
                                        minFontSize = 9.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(7.dp)
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                    }

                    if (untaggedCount > 0 && totalSpendingToman > 0L) {
                        val untaggedShare = ((untaggedSpendingToman.toDouble() / totalSpendingToman.toDouble()) * 100.0)
                            .toInt()
                            .coerceIn(0, 100)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تراکنش‌های بدون برچسب (${PersianCurrencyEngine.toPersianDigits(untaggedCount.toString())} مورد • ${
                                    PersianCurrencyEngine.toPersianDigits(untaggedShare.toString())
                                }٪)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FormattedMoneyText(
                                amountToman = untaggedSpendingToman,
                                unit = unit,
                                privacyMasked = masked,
                                style = MaterialTheme.typography.labelSmall,
                                numberColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.18f) else ext.elevatedSurface.copy(alpha = 0.65f),
        border = BorderStroke(if (selected) 1.2.dp else 0.75.dp, if (selected) accent else ext.cardBorderTop),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaggableTransactionRowCard(
    item: TaggableTransactionItem,
    unit: CurrencyUnit,
    masked: Boolean,
    onEditTags: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val sourceColor = Color(item.sourceType.colorHex)

    TarazinoGlassCard(
        cornerRadius = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_row_${item.transactionKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(sourceColor)
                        )
                        Text(
                            text = item.sourceType.labelFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = sourceColor
                        )
                        Text(
                            text = "• ${PersianCurrencyEngine.toPersianDigits(item.dateJalali)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = item.titleFa,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.subtitleFa.isNotBlank()) {
                        Text(
                            text = item.subtitleFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    FormattedMoneyText(
                        amountToman = item.amountToman,
                        unit = unit,
                        privacyMasked = masked,
                        style = MaterialTheme.typography.labelLarge,
                        numberColor = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (item.isPaid) "تسویه‌شده" else "در جریان",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isPaid) ext.positive else ext.warning
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.assignedTags.isEmpty()) {
                        Text(
                            text = "بدون برچسب سفارشی",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        item.assignedTags.forEach { tag ->
                            val tagColor = Color(tag.colorHex)
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = tagColor.copy(alpha = 0.16f),
                                border = BorderStroke(0.9.dp, tagColor.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(tagColor)
                                    )
                                    Text(
                                        text = tag.nameFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tagColor
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(onClick = onEditTags)
                        .testTag("tx_assign_tags_btn_${item.transactionKey}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Label,
                            contentDescription = "ویرایش برچسب‌های تراکنش",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (item.assignedTags.isEmpty()) "+ برچسب" else "ویرایش",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateCustomTagDialog(
    onDismiss: () -> Unit,
    onConfirmCreate: (name: String, colorHex: Long) -> Unit
) {
    var tagNameInput by remember { mutableStateOf("") }
    var selectedColorHex by remember {
        mutableLongStateOf(TransactionCustomTagEngine.CUSTOM_TAG_COLOR_PALETTE.first())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ایجاد برچسب سفارشی جدید",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = tagNameInput,
                    onValueChange = { tagNameInput = it.take(28) },
                    singleLine = true,
                    label = { Text("نام برچسب (مثلاً: تعمیر خودرو، پروژه الف)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_custom_tag_name_input")
                )
                Text(
                    text = "رنگ اختصاصی برچسب:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TransactionCustomTagEngine.CUSTOM_TAG_COLOR_PALETTE.forEach { hex ->
                        val color = Color(hex)
                        val isPicked = selectedColorHex == hex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isPicked) 2.5.dp else 0.dp,
                                    color = if (isPicked) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorHex = hex }
                        ) {
                            if (isPicked) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "رنگ انتخاب‌شده",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCreate(tagNameInput, selectedColorHex) },
                enabled = tagNameInput.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_create_custom_tag_btn")
            ) {
                Text("ساخت برچسب", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignTagsToTransactionDialog(
    transaction: TaggableTransactionItem,
    allTags: List<TransactionLabelTag>,
    unit: CurrencyUnit,
    masked: Boolean,
    onCreateQuickTag: (name: String, colorHex: Long) -> TransactionLabelTag?,
    onSaveTags: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedIds by remember(transaction.transactionKey) {
        mutableStateOf(transaction.assignedTagIds.toSet())
    }
    var quickTagInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "برچسب‌گذاری تراکنش",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = transaction.titleFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مبلغ تراکنش:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FormattedMoneyText(
                        amountToman = transaction.amountToman,
                        unit = unit,
                        privacyMasked = masked,
                        style = MaterialTheme.typography.labelLarge,
                        numberColor = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = "یک یا چند برچسب انتخاب کنید:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    allTags.forEach { tag ->
                        val isSelected = tag.id in selectedIds
                        val tagColor = Color(tag.colorHex)
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (isSelected) tagColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                if (isSelected) 1.4.dp else 0.8.dp,
                                if (isSelected) tagColor else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    selectedIds = if (isSelected) selectedIds - tag.id else selectedIds + tag.id
                                }
                                .testTag("dialog_pick_tag_${tag.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(tagColor)
                                )
                                Text(
                                    text = tag.nameFa,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected) tagColor else MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = tagColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Inline Quick-Create Custom Tag right inside assignment dialog
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickTagInput,
                        onValueChange = { quickTagInput = it.take(28) },
                        singleLine = true,
                        placeholder = { Text("ساخت برچسب سریع...") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_quick_create_tag_input")
                    )
                    Button(
                        onClick = {
                            val colorHex = TransactionCustomTagEngine.CUSTOM_TAG_COLOR_PALETTE[
                                allTags.size % TransactionCustomTagEngine.CUSTOM_TAG_COLOR_PALETTE.size
                            ]
                            val created = onCreateQuickTag(quickTagInput, colorHex)
                            if (created != null) {
                                selectedIds = selectedIds + created.id
                                quickTagInput = ""
                            }
                        },
                        enabled = quickTagInput.trim().isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("dialog_quick_create_tag_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "افزودن برچسب",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveTags(selectedIds.toList()) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("dialog_save_tx_tags_btn")
            ) {
                Text("ذخیره برچسب‌ها", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}
