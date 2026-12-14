package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import com.example.data.SubRecordType
import com.example.data.TrustPriority
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Brush
import com.example.core.CurrencyUnit
import com.example.ui.TarazinoUiState
import com.example.ui.animation.controllerScreenTransitionLayer
import com.example.ui.animation.rememberScreenNavigationTransition
import com.example.ui.components.CounterpartyMonogramAvatar
import com.example.ui.components.FormattedMoneyText
import com.example.ui.components.JalaliDateSelectorField
import com.example.ui.components.LiquidWaveHealthOrb
import com.example.ui.components.MoneyInputField
import com.example.ui.components.TarazinoAutoSizeText
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoIconBadge
import com.example.ui.components.TarazinoLuminousProgressBar
import com.example.ui.components.TarazinoMiniBrandCard
import com.example.ui.components.TarazinoMotionSpecs
import com.example.ui.components.TarazinoRtlDialog
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.TarazinoSegmentedControl
import com.example.ui.components.TarazinoStaggeredReveal
import com.example.ui.components.TarazinoStatusPill
import com.example.ui.components.formatCompactPersianToman
import com.example.ui.components.tarazinoPressScale
import com.example.ui.components.tourSpotlightTarget
import com.example.ui.theme.LocalTarazinoColors

enum class InstallmentSortOption(val labelFa: String) {
    BY_DUE_DATE("نزدیک‌ترین سررسید"),
    HIGHEST_AMOUNT("بیشترین مبلغ"),
    LOWEST_REMAINING("کمترین مانده")
}

enum class InstallmentFilterMode(val labelFa: String) {
    ALL("همه اقساط"),
    UNPAID_ONLY("پرداخت‌نشده"),
    OVERDUE_ONLY("فقط معوقه"),
    PAID_ONLY("تسویه‌شده")
}

@Composable
fun TreePortfolioScreen(
    uiState: TarazinoUiState,
    onSelectCategory: (EntityCategory?) -> Unit,
    onSelectCounterparty: (CounterpartyEntity) -> Unit,
    onSelectObligation: (ObligationEntity, EntityCategory?) -> Unit,
    onStepBackInTree: () -> Unit,
    onResetTreeToRoot: () -> Unit,
    onOpenWizard: (EntityCategory?, Long?) -> Unit,
    onSaveCounterparty: (CounterpartyEntity) -> Unit,
    onDeleteCounterparty: (Long, String) -> Unit,
    onUpdateObligationDetails: (ObligationEntity) -> Unit,
    onDeleteObligation: (Long, String) -> Unit,
    onQuickPayInstallment: (InstallmentEntity) -> Unit,
    onBatchPayInstallments: (Set<Long>) -> Unit,
    onDetailedInstallmentUpdate: (
        installment: InstallmentEntity,
        customTitle: String,
        customBaseAmountToman: Long,
        customDueDateJalali: String,
        paidAmountToman: Long,
        lateFeeToman: Long,
        discountToman: Long,
        paidDateJalali: String,
        trackingCode: String,
        note: String
    ) -> Unit,
    onAddSingleCustomInstallment: (
        obligationId: Long,
        nextNumber: Int,
        title: String,
        dueDateJalali: String,
        amountToman: Long,
        isAlreadyPaid: Boolean,
        note: String
    ) -> Unit,
    onDeleteSingleInstallment: (Long, String) -> Unit,
    onAddSubRecord: (ObligationEntity, LedgerSubRecordEntity) -> Unit,
    onOpenCounterpartyA4Report: (CounterpartyEntity) -> Unit,
    onOpenObligationA4Report: (ObligationEntity) -> Unit,
    onShowToast: (String) -> Unit,
    onSaveLoanCategory: (
        draftId: Long,
        name: String,
        colorHex: Long,
        iconKey: com.example.data.LoanCategoryIconKey,
        baseCategory: ObligationCategory,
        onSaved: ((com.example.data.LoanCategoryEntity) -> Unit)?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteOrResetLoanCategory: (Long, String) -> Unit = { _, _ -> },
    onUpdateInstallmentReceiptDetails: (
        installment: InstallmentEntity,
        trackingCode: String,
        receiptNote: String,
        paidDateJalali: String,
        attachmentUri: String,
        attachmentLabel: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateObligationColorTag: (
        obligation: ObligationEntity,
        scope: com.example.data.LoanOwnershipScope,
        customLabel: String,
        colorHex: Long
    ) -> Unit = { _, _, _, _ -> },
    onOpenContractScanner: () -> Unit = {},
    tourScrollIndex: Int? = null
) {
    val context = LocalContext.current
    val unit = uiState.preferences.currencyUnit
    val masked = uiState.preferences.privacyMaskEnabled
    val drill = uiState.treeDrill
    val listState = rememberLazyListState()

    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(InstallmentSortOption.BY_DUE_DATE) }
    var filterMode by remember { mutableStateOf(InstallmentFilterMode.ALL) }
    var batchSelectionIds by remember(drill.selectedObligationId) { mutableStateOf(setOf<Long>()) }

    var editingCounterparty by remember { mutableStateOf<CounterpartyEntity?>(null) }
    var showAddCounterpartyModalForCategory by remember { mutableStateOf<EntityCategory?>(null) }
    var editingObligation by remember { mutableStateOf<ObligationEntity?>(null) }
    var editingInstallment by remember { mutableStateOf<InstallmentEntity?>(null) }
    var addingCustomInstallmentToObligation by remember { mutableStateOf<ObligationEntity?>(null) }
    var addingSubRecordToObligation by remember { mutableStateOf<ObligationEntity?>(null) }
    var selectedLiabilityFilter by remember {
        mutableStateOf<com.example.domain.ActiveLiabilityFilterSelection>(
            com.example.domain.ActiveLiabilityFilterSelection.All
        )
    }
    var liabilitySortMode by remember {
        mutableStateOf(com.example.domain.ActiveLiabilitySortMode.NEXT_DUE_DATE)
    }
    var activeLiabilitiesOnly by remember { mutableStateOf(true) }
    var showLoanCategoryManagerDialog by remember { mutableStateOf(false) }
    var showLoanCalendarDialog by remember { mutableStateOf(false) }
    var showPaymentHistoryDialog by remember { mutableStateOf(false) }
    var showDebtTimelineDialog by remember { mutableStateOf(false) }
    var selectedColorTagFilter by remember {
        mutableStateOf<com.example.domain.LoanColorTagFilter>(
            com.example.domain.LoanColorTagFilter.All
        )
    }
    var colorTaggingObligation by remember { mutableStateOf<ObligationEntity?>(null) }

    val loanColorTagBreakdown = remember(
        uiState.obligations,
        uiState.installments,
        activeLiabilitiesOnly
    ) {
        com.example.domain.LoanColorTagEngine.analyzePortfolioBreakdown(
            obligations = uiState.obligations,
            installments = uiState.installments,
            activeOnly = activeLiabilitiesOnly
        )
    }

    val activeLiabilityFilterResult = remember(
        uiState.obligations,
        uiState.installments,
        uiState.loanCategories,
        selectedLiabilityFilter,
        liabilitySortMode,
        activeLiabilitiesOnly
    ) {
        com.example.domain.ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
            obligations = uiState.obligations,
            installments = uiState.installments,
            effectiveCategories = uiState.loanCategories,
            selection = selectedLiabilityFilter,
            sortMode = liabilitySortMode,
            activeOnly = activeLiabilitiesOnly
        )
    }

    LaunchedEffect(tourScrollIndex) {
        if (tourScrollIndex != null && tourScrollIndex >= 0) {
            listState.animateScrollToItem(tourScrollIndex)
        }
    }

    val selectedCounterparty = remember(drill.selectedCounterpartyId, uiState.counterparties) {
        uiState.counterparties.find { it.id == drill.selectedCounterpartyId }
    }
    val selectedObligation = remember(drill.selectedObligationId, uiState.obligations) {
        uiState.obligations.find { it.id == drill.selectedObligationId }
    }

    val orderedCategories = remember {
        listOf(
            EntityCategory.BNPL_PLATFORM,
            EntityCategory.BANK,
            EntityCategory.INSTITUTION,
            EntityCategory.PERSON
        )
    }

    val drillDepth = when {
        searchQuery.isNotBlank() -> 4
        selectedObligation != null -> 3
        selectedCounterparty != null -> 2
        drill.selectedCategory != null -> 1
        else -> 0
    }
    val drillKey = "${searchQuery.isNotBlank()}_${drill.selectedCategory?.name}_${drill.selectedCounterpartyId}_${drill.selectedObligationId}"
    val drillState = drillDepth to drillKey
    val animationController = com.example.ui.animation.LocalAnimationController.current
    val drillChannel = animationController.rememberScreenNavigationTransition(
        targetState = drillState,
        channelKey = com.example.ui.animation.AnimationController.CHANNEL_TREE_DRILL_NAV,
        directionResolver = { prev, curr -> if (curr.first >= prev.first) -1 else 1 }
    )

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .controllerScreenTransitionLayer(
                channel = drillChannel,
                slideOffsetPx = 34f,
                minAlpha = 0.35f,
                minScale = 0.98f
            )
            .testTag("tree_portfolio_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Sleek Floating Glass Search Bar & Contextual Quick Add + Dynamic Breadcrumb
        item(key = "tree_command_and_breadcrumb_bar", contentType = "header_bar") {
            val ext = LocalTarazinoColors.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tourSpotlightTarget("tree_command_bar"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (ext.isDark) {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (searchQuery.isNotBlank()) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                ext.cardBorderTop
                            }
                        ),
                        shadowElevation = if (ext.isDark) 0.dp else 2.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "جستجو در اقساط، اسنپ‌پی، بانک‌ها...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "پاک کردن جستجو",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tree_search_input")
                        )
                    }

                    // 54dp Payment History & Receipts Log Button
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.4f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(54.dp)
                            .tarazinoPressScale(
                                scaleDown = 0.92f,
                                onClick = { showPaymentHistoryDialog = true }
                            )
                            .testTag("tree_open_payment_history_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "تاریخچه پرداخت‌ها و یادداشت رسید",
                                tint = ext.positive,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }

                    // 54dp Interactive Debt Payoff Milestones Timeline Button
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.42f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(54.dp)
                            .tarazinoPressScale(
                                scaleDown = 0.92f,
                                onClick = { showDebtTimelineDialog = true }
                            )
                            .testTag("tree_open_debt_timeline_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Timeline,
                                contentDescription = "خط زمانی نقاط عطف تسویه بدهی‌ها",
                                tint = ext.warning,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }

                    // 54dp Visual Jalali Active Loans Calendar Button
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(54.dp)
                            .tarazinoPressScale(
                                scaleDown = 0.92f,
                                onClick = { showLoanCalendarDialog = true }
                            )
                            .testTag("tree_open_loan_calendar_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "تقویم شمسی اقساط و مایلستون‌های وام",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }

                    // Sleek 54dp Glowing Quick-Add Squircle (aligned with search field height)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(54.dp)
                            .tarazinoPressScale(
                                scaleDown = 0.92f,
                                onClick = {
                                    onOpenWizard(
                                        drill.selectedCategory ?: selectedCounterparty?.categoryEnum,
                                        drill.selectedCounterpartyId
                                    )
                                }
                            )
                            .testTag("tree_open_wizard_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "ثبت قسط جدید",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // 1-Tap ML Kit OCR Loan Contract & Photo Receipt Scanner Quick Action Bar
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (ext.isDark) 0.42f else 0.58f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tarazinoPressScale(scaleDown = 0.98f, onClick = onOpenContractScanner)
                        .testTag("tree_open_ocr_scanner_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.ui.components.TarazinoIconBadge(
                            icon = Icons.Default.DocumentScanner,
                            accentColor = MaterialTheme.colorScheme.primary,
                            size = 38.dp,
                            iconSize = 20.dp,
                            cornerRadius = 12.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "اسکن قرارداد و رسید وام (ML Kit OCR)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "استخراج خودکار اصل وام، نرخ سود و تعداد اقساط از عکس",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "اسکن عکس",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Compact Interactive Breadcrumb Bar (visible only when drilled into a folder)
                com.example.ui.components.TarazinoSpringVisibility(
                    visible = drill.selectedCategory != null || drill.selectedCounterpartyId != null || drill.selectedObligationId != null
                ) {
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(0.9.dp, ext.cardBorderTop),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .size(32.dp)
                                    .tarazinoPressScale(onClick = onStepBackInTree)
                                    .testTag("tree_step_back_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "بازگشت به سطح قبل",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(2.dp))

                            BreadcrumbPill(
                                text = "همه دسته‌ها",
                                isActive = false,
                                onClick = onResetTreeToRoot
                            )

                            drill.selectedCategory?.let { cat ->
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                BreadcrumbPill(
                                    text = cat.badgeFa,
                                    isActive = drill.selectedCounterpartyId == null && drill.selectedObligationId == null,
                                    onClick = { onSelectCategory(cat) }
                                )
                            }

                            selectedCounterparty?.let { cp ->
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                BreadcrumbPill(
                                    text = cp.name,
                                    isActive = drill.selectedObligationId == null,
                                    onClick = { onSelectCounterparty(cp) }
                                )
                            }

                            selectedObligation?.let { ob ->
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                BreadcrumbPill(
                                    text = ob.title,
                                    isActive = true,
                                    onClick = {}
                                )
                            }
                        }
                    }
                }

            }
        }

        // If user is searching globally, show clean categorized search results
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim()
            val matchedCounterparties = uiState.counterparties.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true) ||
                    it.categoryEnum.labelFa.contains(q, ignoreCase = true)
            }
            val matchedObligations = uiState.obligations.filter { ob ->
                val cpName = uiState.counterparties.find { it.id == ob.counterpartyId }?.name.orEmpty()
                ob.title.contains(q, ignoreCase = true) ||
                    ob.notes.contains(q, ignoreCase = true) ||
                    ob.trackingOrCheckCode.contains(q, ignoreCase = true) ||
                    cpName.contains(q, ignoreCase = true)
            }

            item(key = "tree_search_summary_header", contentType = "section_header") {
                Text(
                    text = "نتایج جستجو برای «$q» (${PersianCurrencyEngine.toPersianDigits((matchedCounterparties.size + matchedObligations.size).toString())} مورد)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            itemsIndexed(matchedCounterparties, key = { _, cp -> "search_cp_${cp.id}" }) { idx, cp ->
                TarazinoStaggeredReveal(
                    index = idx,
                    modifier = Modifier.animateItem(
                        fadeInSpec = TarazinoMotionSpecs.fluidBouncySpring(),
                        placementSpec = TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                        fadeOutSpec = TarazinoMotionSpecs.fluidBouncySpring()
                    )
                ) {
                    SubProviderFolderCard(
                        counterparty = cp,
                        obligations = uiState.obligations.filter { it.counterpartyId == cp.id },
                        installments = uiState.installments,
                        currencyUnit = unit,
                        privacyMasked = masked,
                        onClickProvider = {
                            searchQuery = ""
                            onSelectCounterparty(cp)
                        },
                        onAddPurchaseHere = {
                            searchQuery = ""
                            onOpenWizard(cp.categoryEnum, cp.id)
                        },
                        onOpenA4Report = { onOpenCounterpartyA4Report(cp) }
                    )
                }
            }

            itemsIndexed(matchedObligations, key = { _, ob -> "search_ob_${ob.id}" }) { idx, ob ->
                val cp = uiState.counterparties.find { it.id == ob.counterpartyId }
                val obInst = uiState.installments.filter { it.obligationId == ob.id }
                TarazinoStaggeredReveal(
                    index = idx,
                    modifier = Modifier.animateItem(
                        fadeInSpec = TarazinoMotionSpecs.fluidBouncySpring(),
                        placementSpec = TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                        fadeOutSpec = TarazinoMotionSpecs.fluidBouncySpring()
                    )
                ) {
                    ObligationSummaryRowCard(
                        obligation = ob,
                        counterparty = cp,
                        installments = obInst,
                        currencyUnit = unit,
                        privacyMasked = masked,
                        loanCategories = uiState.loanCategories,
                        onOpenDetail = {
                            searchQuery = ""
                            onSelectObligation(ob, cp?.categoryEnum)
                        },
                        onEditObligation = { editingObligation = ob },
                        onEditColorTag = { colorTaggingObligation = ob },
                        onOpenA4 = { onOpenObligationA4Report(ob) }
                    )
                }
            }
        } else {
            // Normal Hierarchical Tree Explorer & Active Loan List
            when {
                // LEVEL 4: Specific Obligation Detail, Batch Pay & Granular Per-Installment Editable Table
                selectedObligation != null -> {
                    val ob = selectedObligation
                    val cp = selectedCounterparty ?: uiState.counterparties.find { it.id == ob.counterpartyId }
                    val rawInstallments = uiState.installments.filter { it.obligationId == ob.id }
                    val unpaidIds = rawInstallments.filter { it.statusEnum != InstallmentStatus.PAID }.map { it.id }.toSet()

                    val filteredAndSortedInstallments = rawInstallments
                        .filter { inst ->
                            when (filterMode) {
                                InstallmentFilterMode.ALL -> true
                                InstallmentFilterMode.UNPAID_ONLY -> inst.statusEnum != InstallmentStatus.PAID
                                InstallmentFilterMode.OVERDUE_ONLY -> inst.statusEnum == InstallmentStatus.OVERDUE
                                InstallmentFilterMode.PAID_ONLY -> inst.statusEnum == InstallmentStatus.PAID
                            }
                        }
                        .let { list ->
                            when (sortOption) {
                                InstallmentSortOption.BY_DUE_DATE -> list.sortedBy { it.dueDateJalali }
                                InstallmentSortOption.HIGHEST_AMOUNT -> list.sortedByDescending { it.effectiveTotalToman }
                                InstallmentSortOption.LOWEST_REMAINING -> list.sortedBy { it.remainingToman }
                            }
                        }

                    val obSubRecords = uiState.subRecords.filter { it.obligationId == ob.id }

                    item(key = "tree_ob_header_${ob.id}", contentType = "detail_header") {
                        ObligationGranularHeaderCard(
                            obligation = ob,
                            counterparty = cp,
                            installments = rawInstallments,
                            currencyUnit = unit,
                            privacyMasked = masked,
                            loanCategories = uiState.loanCategories,
                            onEditObligation = { editingObligation = ob },
                            onEditColorTag = { colorTaggingObligation = ob },
                            onAddCustomInstallment = { addingCustomInstallmentToObligation = ob },
                            onAddSubRecord = { addingSubRecordToObligation = ob },
                            onExportA4 = { onOpenObligationA4Report(ob) },
                            onDeleteObligation = { onDeleteObligation(ob.id, ob.title) }
                        )
                    }

                    // Batch Multi-Installment Settlement Banner (تسویه گروهی چند قسط با هم)
                    if (unpaidIds.isNotEmpty()) {
                        item(key = "tree_ob_batch_pay_${ob.id}", contentType = "action_card") {
                            val ext = LocalTarazinoColors.current
                            val selectedTotalToman = rawInstallments
                                .filter { it.id in batchSelectionIds && it.statusEnum != InstallmentStatus.PAID }
                                .sumOf { it.remainingToman }

                            TarazinoGlassCard(
                                cornerRadius = 20.dp,
                                accentBorderColor = if (batchSelectionIds.isNotEmpty()) ext.positive else null,
                                containerColor = if (batchSelectionIds.isNotEmpty()) {
                                    ext.positive.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            TarazinoIconBadge(
                                                icon = Icons.Default.DoneAll,
                                                accentColor = ext.positive,
                                                size = 36.dp,
                                                iconSize = 18.dp,
                                                cornerRadius = 11.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                TarazinoAutoSizeText(
                                                    text = "تسویه گروهی چند قسط",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    minFontSize = 10.sp,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                TarazinoAutoSizeText(
                                                    text = "اقساط دلخواه را انتخاب و یکجا تسویه کنید",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    minFontSize = 8.5.sp,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(6.dp))

                                        TextButton(
                                            onClick = {
                                                batchSelectionIds = if (batchSelectionIds.size == unpaidIds.size) {
                                                    emptySet()
                                                } else {
                                                    unpaidIds
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("batch_select_all_unpaid_btn")
                                        ) {
                                            Text(
                                                text = if (batchSelectionIds.size == unpaidIds.size) "لغو" else "همه (${PersianCurrencyEngine.toPersianDigits(unpaidIds.size.toString())})",
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    com.example.ui.components.TarazinoSpringVisibility(
                                        visible = batchSelectionIds.isNotEmpty()
                                    ) {
                                        Column(modifier = Modifier.padding(top = 10.dp)) {
                                            HorizontalDivider(color = ext.positive.copy(alpha = 0.25f))
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${PersianCurrencyEngine.toPersianDigits(batchSelectionIds.size.toString())} قسط انتخاب‌شده",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    FormattedMoneyText(
                                                        amountToman = selectedTotalToman,
                                                        unit = unit,
                                                        privacyMasked = masked,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        numberColor = ext.positive
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(8.dp))

                                                Button(
                                                    onClick = {
                                                        onBatchPayInstallments(batchSelectionIds)
                                                        batchSelectionIds = emptySet()
                                                    },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = ext.positive),
                                                    modifier = Modifier.testTag("confirm_batch_pay_btn")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = ext.onPositive,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "تسویه یکجا",
                                                        color = ext.onPositive,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Running Ledger Sub-Records Section (if any exist)
                    if (obSubRecords.isNotEmpty()) {
                        item(key = "tree_ob_subrecords_${ob.id}", contentType = "subrecords_card") {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "ریزتراکنش‌های دفتری این پرونده (${PersianCurrencyEngine.toPersianDigits(obSubRecords.size.toString())} مورد)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    val extLedger = LocalTarazinoColors.current
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 240.dp)
                                            .testTag("tree_ob_subrecords_lazy_list")
                                    ) {
                                        items(
                                            items = obSubRecords,
                                            key = { sr -> "sub_record_${sr.id}" },
                                            contentType = { "sub_record_row" }
                                        ) { sr ->
                                            val isCharge = sr.recordTypeEnum == SubRecordType.CHARGE
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    TarazinoAutoSizeText(
                                                        text = sr.title,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        minFontSize = 9.5.sp,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    Text(
                                                        text = PersianCurrencyEngine.toPersianDigits(sr.dateJalali),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                TarazinoAutoSizeText(
                                                    text = PersianCurrencyEngine.formatSignedAmount(
                                                        amountToman = if (isCharge) sr.amountToman else -sr.amountToman,
                                                        unit = unit,
                                                        forcePositiveSign = isCharge,
                                                        privacyMasked = masked
                                                    ),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCharge) extLedger.warning else extLedger.positive,
                                                    maxLines = 1,
                                                    minFontSize = 8.5.sp,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.widthIn(max = 152.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Clean Separated Segmented Filter + Sort Cycle Bar for Installments
                    item(key = "tree_ob_inst_filter_bar_${ob.id}", contentType = "filter_bar") {
                        val ext = LocalTarazinoColors.current
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TarazinoAutoSizeText(
                                    text = "جدول اقساط (${PersianCurrencyEngine.toPersianDigits(filteredAndSortedInstallments.size.toString())})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    minFontSize = 10.sp,
                                    modifier = Modifier.weight(1f)
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Tactile Sort Cycle Pill
                                    val shortSortLabel = when (sortOption) {
                                        InstallmentSortOption.BY_DUE_DATE -> "سررسید"
                                        InstallmentSortOption.HIGHEST_AMOUNT -> "مبلغ"
                                        InstallmentSortOption.LOWEST_REMAINING -> "مانده"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(0.8.dp, ext.cardBorderTop),
                                        modifier = Modifier.tarazinoPressScale(
                                            onClick = {
                                                val entries = InstallmentSortOption.entries
                                                val nextIdx = (entries.indexOf(sortOption) + 1) % entries.size
                                                sortOption = entries[nextIdx]
                                            }
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                                contentDescription = "تغییر مرتب‌سازی",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = shortSortLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Compact Add Single Installment Pill
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        modifier = Modifier.tarazinoPressScale(
                                            onClick = { addingCustomInstallmentToObligation = ob }
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "افزودن قسط جدید",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = "قسط",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            val filterShortLabels = listOf("همه", "باز", "معوقه", "تسویه")
                            TarazinoSegmentedControl(
                                options = filterShortLabels,
                                selectedIndex = InstallmentFilterMode.entries.indexOf(filterMode).coerceAtLeast(0),
                                onSelectIndex = { idx ->
                                    filterMode = InstallmentFilterMode.entries[idx]
                                },
                                compact = true
                            )
                        }
                    }

                    itemsIndexed(filteredAndSortedInstallments, key = { _, inst -> "inst_${inst.id}" }) { idx, inst ->
                        val isSelectedForBatch = inst.id in batchSelectionIds
                        TarazinoStaggeredReveal(
                            index = idx,
                            modifier = Modifier.animateItem(
                                fadeInSpec = TarazinoMotionSpecs.fluidBouncySpring(),
                                placementSpec = TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                                fadeOutSpec = TarazinoMotionSpecs.fluidBouncySpring()
                            )
                        ) {
                            GranularInstallmentItemCard(
                                installment = inst,
                                currencyUnit = unit,
                                privacyMasked = masked,
                                isBatchChecked = isSelectedForBatch,
                                onToggleBatchCheck = {
                                    batchSelectionIds = if (isSelectedForBatch) {
                                        batchSelectionIds - inst.id
                                    } else {
                                        batchSelectionIds + inst.id
                                    }
                                },
                                onQuickPay = { onQuickPayInstallment(inst) },
                                onEditInstallment = { editingInstallment = inst }
                            )
                        }
                    }
                }

                // LEVEL 3: Selected Sub-Provider Hub (e.g., اسنپ‌پی or دیجی‌پی or بانک مهر ایران)
                selectedCounterparty != null -> {
                    val cp = selectedCounterparty
                    val cpObligations = uiState.obligations.filter { it.counterpartyId == cp.id }
                    val cpObIds = cpObligations.map { it.id }.toSet()
                    val cpInstallments = uiState.installments.filter { it.obligationId in cpObIds }

                    val sortedCpObligations = cpObligations.let { list ->
                        when (sortOption) {
                            InstallmentSortOption.BY_DUE_DATE -> list.sortedBy { it.firstDueDateJalali }
                            InstallmentSortOption.HIGHEST_AMOUNT -> list.sortedByDescending { it.netPayableToman }
                            InstallmentSortOption.LOWEST_REMAINING -> list.sortedBy { ob ->
                                cpInstallments.filter { it.obligationId == ob.id }.sumOf { it.remainingToman }
                            }
                        }
                    }

                    item(key = "tree_cp_header_${cp.id}", contentType = "detail_header") {
                        SubProviderDetailHubHeaderCard(
                            counterparty = cp,
                            obligationsCount = cpObligations.size,
                            installments = cpInstallments,
                            currencyUnit = unit,
                            privacyMasked = masked,
                            onCopyText = { label, text ->
                                copyToClipboard(context, label, text)
                                onShowToast("$label در حافظه کپی شد.")
                            },
                            onAddPurchaseForProvider = { onOpenWizard(cp.categoryEnum, cp.id) },
                            onEditProvider = { editingCounterparty = cp },
                            onDeleteProvider = { onDeleteCounterparty(cp.id, cp.name) },
                            onExportA4 = { onOpenCounterpartyA4Report(cp) }
                        )
                    }

                    item(key = "tree_cp_obligations_header_${cp.id}", contentType = "section_header") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TarazinoAutoSizeText(
                                    text = "پرونده‌های «${cp.name}»",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    minFontSize = 10.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${PersianCurrencyEngine.toPersianDigits(cpObligations.size.toString())} پرونده",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            if (cpObligations.size > 1) {
                                Spacer(modifier = Modifier.height(8.dp))
                                TarazinoSegmentedControl(
                                    options = listOf("نزدیک‌ترین سررسید", "بیشترین مبلغ", "کمترین مانده"),
                                    selectedIndex = InstallmentSortOption.entries.indexOf(sortOption).coerceAtLeast(0),
                                    onSelectIndex = { idx -> sortOption = InstallmentSortOption.entries[idx] },
                                    compact = true
                                )
                            }
                        }
                    }

                    val cpFilteredLiabilities = com.example.domain.ActiveLiabilityCategoryFilterEngine.filterAndSortLiabilities(
                        obligations = cpObligations,
                        installments = cpInstallments,
                        effectiveCategories = uiState.loanCategories,
                        selection = selectedLiabilityFilter,
                        sortMode = liabilitySortMode,
                        activeOnly = activeLiabilitiesOnly
                    )

                    if (cpObligations.isNotEmpty()) {
                        item(key = "tree_cp_category_filter_pills_${cp.id}", contentType = "filter_pill_row") {
                            com.example.ui.components.ActiveLiabilityCategoryFilterPillRow(
                                filterResult = cpFilteredLiabilities,
                                categories = uiState.loanCategories,
                                selectedFilter = selectedLiabilityFilter,
                                sortMode = liabilitySortMode,
                                activeOnly = activeLiabilitiesOnly,
                                currencyUnit = unit,
                                privacyMasked = masked,
                                onSelectFilter = { selectedLiabilityFilter = it },
                                onSelectSortMode = { liabilitySortMode = it },
                                onToggleActiveOnly = { activeLiabilitiesOnly = it },
                                onOpenCategoryManager = { showLoanCategoryManagerDialog = true }
                            )
                        }
                    }

                    if (sortedCpObligations.isEmpty()) {
                        item(key = "tree_cp_empty_obligations_${cp.id}", contentType = "empty_state") {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp)
                                ) {
                                    Text(
                                        text = "هنوز هیچ خرید یا وامی برای «${cp.name}» ثبت نشده است.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { onOpenWizard(cp.categoryEnum, cp.id) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.AddCircle, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        TarazinoAutoSizeText(
                                            text = "ثبت اولین خرید / قسط برای ${cp.name}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            minFontSize = 9.5.sp,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (cpFilteredLiabilities.filteredEntries.isEmpty() && selectedLiabilityFilter != com.example.domain.ActiveLiabilityFilterSelection.All) {
                        item(key = "tree_cp_filtered_empty_${cp.id}", contentType = "empty_state") {
                            com.example.ui.components.ActiveLiabilityFilteredEmptyCard(
                                categoryLabelFa = com.example.domain.ActiveLiabilityCategoryFilterEngine.selectionLabelFa(
                                    selectedLiabilityFilter,
                                    uiState.loanCategories
                                ),
                                activeOnly = activeLiabilitiesOnly,
                                onResetFilter = { selectedLiabilityFilter = com.example.domain.ActiveLiabilityFilterSelection.All },
                                onAddNewLiability = { onOpenWizard(cp.categoryEnum, cp.id) }
                            )
                        }
                    } else {
                        val visibleCpObligations = if (
                            selectedLiabilityFilter == com.example.domain.ActiveLiabilityFilterSelection.All && !activeLiabilitiesOnly
                        ) {
                            sortedCpObligations
                        } else {
                            cpFilteredLiabilities.filteredEntries.map { it.obligation }
                        }
                        itemsIndexed(visibleCpObligations, key = { _, ob -> "cp_ob_${ob.id}" }) { idx, ob ->
                            val obInst = cpInstallments.filter { it.obligationId == ob.id }
                            TarazinoStaggeredReveal(
                                index = idx,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = TarazinoMotionSpecs.fluidBouncySpring(),
                                    placementSpec = TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                                    fadeOutSpec = TarazinoMotionSpecs.fluidBouncySpring()
                                )
                            ) {
                                ObligationSummaryRowCard(
                                    obligation = ob,
                                    counterparty = cp,
                                    installments = obInst,
                                    currencyUnit = unit,
                                    privacyMasked = masked,
                                    loanCategories = uiState.loanCategories,
                                    onOpenDetail = { onSelectObligation(ob, cp.categoryEnum) },
                                    onEditObligation = { editingObligation = ob },
                                    onEditColorTag = { colorTaggingObligation = ob },
                                    onOpenA4 = { onOpenObligationA4Report(ob) }
                                )
                            }
                        }
                    }
                }

                // LEVEL 2: Selected Parent Category (e.g., خرید اقساطی BNPL -> shows اسنپ‌پی, دیجی‌پی, ...)
                drill.selectedCategory != null -> {
                    val cat = drill.selectedCategory
                    val subProviders = uiState.counterparties.filter { it.categoryEnum == cat }

                    item(key = "tree_cat_header_${cat.name}", contentType = "detail_header") {
                        val catAccent = Color(cat.defaultColorHex)
                        TarazinoGlassCard(
                            cornerRadius = 22.dp,
                            accentBorderColor = catAccent.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    TarazinoIconBadge(
                                        icon = categoryIcon(cat),
                                        accentColor = catAccent,
                                        size = 44.dp,
                                        iconSize = 22.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        TarazinoAutoSizeText(
                                            text = cat.labelFa,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            minFontSize = 11.sp,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        TarazinoAutoSizeText(
                                            text = "${PersianCurrencyEngine.toPersianDigits(subProviders.size.toString())} زیرمجموعه / طرف پرداخت",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            minFontSize = 8.5.sp,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { showAddCounterpartyModalForCategory = cat },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, catAccent.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("add_subprovider_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = catAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("جدید", color = catAccent, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }

                    itemsIndexed(subProviders, key = { _, cp -> "sub_cp_${cp.id}" }) { idx, cp ->
                        TarazinoStaggeredReveal(
                            index = idx,
                            modifier = Modifier.animateItem(
                                fadeInSpec = TarazinoMotionSpecs.fluidBouncySpring(),
                                placementSpec = TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                                fadeOutSpec = TarazinoMotionSpecs.fluidBouncySpring()
                            )
                        ) {
                            SubProviderFolderCard(
                                counterparty = cp,
                                obligations = uiState.obligations.filter { it.counterpartyId == cp.id },
                                installments = uiState.installments,
                                currencyUnit = unit,
                                privacyMasked = masked,
                                onClickProvider = { onSelectCounterparty(cp) },
                                onAddPurchaseHere = { onOpenWizard(cat, cp.id) },
                                onOpenA4Report = { onOpenCounterpartyA4Report(cp) }
                            )
                        }
                    }
                }

                // LEVEL 1 (ROOT): Executive 3-KPI Vault Strip + 2x2 Visual Bento Category Grid + Quick-Jump Deck
                else -> {
                    // Executive 3-KPI Portfolio Vault Strip
                    item(key = "tree_root_executive_kpi_strip", contentType = "hero_card") {
                        val totalObligationsCount = uiState.obligations.size
                        val unpaidInstCount = uiState.installments.count { it.statusEnum != InstallmentStatus.PAID }
                        val totalPayableAll = uiState.installments.sumOf { it.effectiveTotalToman }
                        val totalPaidAll = uiState.installments.sumOf { it.paidAmountToman }
                        val settledPctAll = if (totalPayableAll > 0L) {
                            ((totalPaidAll.toFloat() / totalPayableAll.toFloat()) * 100f).toInt().coerceIn(0, 100)
                        } else 100
                        val settledRatioAll = if (totalPayableAll > 0L) {
                            (totalPaidAll.toFloat() / totalPayableAll.toFloat()).coerceIn(0f, 1f)
                        } else 1f
                        val ext = LocalTarazinoColors.current

                        TarazinoGlassCard(
                            cornerRadius = 22.dp,
                            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LiquidWaveHealthOrb(
                                    progress = settledRatioAll,
                                    accentColor = ext.positive,
                                    centerPrimaryText = "${PersianCurrencyEngine.toPersianDigits(settledPctAll.toString())}٪",
                                    centerSubText = "تسویه",
                                    size = 56.dp
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    TarazinoAutoSizeText(
                                        text = PersianCurrencyEngine.toPersianDigits(totalObligationsCount.toString()),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        minFontSize = 11.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    TarazinoAutoSizeText(
                                        text = "پرونده فعال",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        minFontSize = 8.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(ext.cardBorderTop)
                                )

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    TarazinoAutoSizeText(
                                        text = PersianCurrencyEngine.toPersianDigits(unpaidInstCount.toString()),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = ext.warning,
                                        maxLines = 1,
                                        minFontSize = 11.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    TarazinoAutoSizeText(
                                        text = "قسط در انتظار",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        minFontSize = 8.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(ext.cardBorderTop)
                                )

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    TarazinoAutoSizeText(
                                        text = PersianCurrencyEngine.toPersianDigits(uiState.counterparties.size.toString()),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        minFontSize = 11.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    TarazinoAutoSizeText(
                                        text = "طرف پرداخت",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        minFontSize = 8.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    // Active Liabilities Loan List with Category Filter Pill Row (Mortgage / Personal / Credit Card)
                    item(key = "tree_root_active_loans_header", contentType = "section_header") {
                        TarazinoSectionHeader(
                            title = "لیست وام‌ها و بدهی‌های فعال",
                            subtitle = "فیلتر فوری بر اساس وام مسکن، وام شخصی یا کارت اعتباری",
                            icon = Icons.Default.AccountBalance,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }

                    item(key = "tree_root_category_filter_pills", contentType = "filter_pill_row") {
                        com.example.ui.components.ActiveLiabilityCategoryFilterPillRow(
                            filterResult = activeLiabilityFilterResult,
                            categories = uiState.loanCategories,
                            selectedFilter = selectedLiabilityFilter,
                            sortMode = liabilitySortMode,
                            activeOnly = activeLiabilitiesOnly,
                            currencyUnit = unit,
                            privacyMasked = masked,
                            onSelectFilter = { selectedLiabilityFilter = it },
                            onSelectSortMode = { liabilitySortMode = it },
                            onToggleActiveOnly = { activeLiabilitiesOnly = it },
                            onOpenCategoryManager = { showLoanCategoryManagerDialog = true }
                        )
                    }

                    item(key = "tree_root_color_tag_filter_strip", contentType = "tag_filter_row") {
                        com.example.ui.components.LoanColorTagFilterStrip(
                            breakdown = loanColorTagBreakdown,
                            selectedFilter = selectedColorTagFilter,
                            currencyUnit = unit,
                            privacyMasked = masked,
                            onSelectFilter = { selectedColorTagFilter = it }
                        )
                    }

                    val displayedRootActiveLoans = activeLiabilityFilterResult.filteredEntries.filter { entry ->
                        com.example.domain.LoanColorTagEngine.matchesFilter(entry.obligation, selectedColorTagFilter)
                    }

                    if (displayedRootActiveLoans.isEmpty()) {
                        item(key = "tree_root_filtered_loans_empty", contentType = "empty_state") {
                            val activeLabel = buildString {
                                append(
                                    com.example.domain.ActiveLiabilityCategoryFilterEngine.selectionLabelFa(
                                        selectedLiabilityFilter,
                                        uiState.loanCategories
                                    )
                                )
                                if (selectedColorTagFilter !is com.example.domain.LoanColorTagFilter.All) {
                                    append(" / ")
                                    append(com.example.domain.LoanColorTagEngine.filterLabelFa(selectedColorTagFilter))
                                }
                            }
                            com.example.ui.components.ActiveLiabilityFilteredEmptyCard(
                                categoryLabelFa = activeLabel,
                                activeOnly = activeLiabilitiesOnly,
                                onResetFilter = {
                                    selectedLiabilityFilter = com.example.domain.ActiveLiabilityFilterSelection.All
                                    selectedColorTagFilter = com.example.domain.LoanColorTagFilter.All
                                },
                                onAddNewLiability = { onOpenWizard(null, null) }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = displayedRootActiveLoans,
                            key = { _, item -> "root_active_loan_${item.obligation.id}" }
                        ) { idx, entry ->
                            val cp = uiState.counterparties.find { it.id == entry.obligation.counterpartyId }
                            TarazinoStaggeredReveal(
                                index = idx,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = TarazinoMotionSpecs.fluidBouncySpring(),
                                    placementSpec = TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                                    fadeOutSpec = TarazinoMotionSpecs.fluidBouncySpring()
                                )
                            ) {
                                ObligationSummaryRowCard(
                                    obligation = entry.obligation,
                                    counterparty = cp,
                                    installments = entry.installments,
                                    currencyUnit = unit,
                                    privacyMasked = masked,
                                    loanCategories = uiState.loanCategories,
                                    onOpenDetail = {
                                        onSelectObligation(entry.obligation, cp?.categoryEnum)
                                    },
                                    onEditObligation = { editingObligation = entry.obligation },
                                    onEditColorTag = { colorTaggingObligation = entry.obligation },
                                    onOpenA4 = { onOpenObligationA4Report(entry.obligation) }
                                )
                            }
                        }
                    }

                    item(key = "tree_root_categories_header", contentType = "section_header") {
                        TarazinoSectionHeader(
                            title = "دسته‌بندی طرف‌های پرداخت",
                            subtitle = "دسته اصلی ← زیرمجموعه (اسنپ‌پی، بانک‌ها...) ← اقساط",
                            icon = Icons.Default.Folder,
                            accentColor = MaterialTheme.colorScheme.primary
                        )
                    }

                    // 2x2 Bento Grid of the 4 Parent Categories
                    val categoryRows = orderedCategories.chunked(2)
                    items(categoryRows.size, key = { "bento_row_$it" }) { rowIdx ->
                        val pair = categoryRows[rowIdx]
                        TarazinoStaggeredReveal(
                            index = rowIdx,
                            modifier = Modifier.animateItem(
                                fadeInSpec = TarazinoMotionSpecs.fluidBouncySpring(),
                                placementSpec = TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                                fadeOutSpec = TarazinoMotionSpecs.fluidBouncySpring()
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                            pair.forEach { cat ->
                                val catProviders = uiState.counterparties.filter { it.categoryEnum == cat }
                                val catProviderIds = catProviders.map { it.id }.toSet()
                                val catObligations = uiState.obligations.filter { it.counterpartyId in catProviderIds }
                                val catObIds = catObligations.map { it.id }.toSet()
                                val catInstallments = uiState.installments.filter { it.obligationId in catObIds }

                                CategoryBentoTile(
                                    category = cat,
                                    subProvidersCount = catProviders.size,
                                    obligationsCount = catObligations.size,
                                    installments = catInstallments,
                                    currencyUnit = unit,
                                    privacyMasked = masked,
                                    onOpenCategoryFolder = { onSelectCategory(cat) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(
                                            if (cat == EntityCategory.BNPL_PLATFORM) {
                                                Modifier.tourSpotlightTarget("tree_parent_category_bnpl")
                                            } else Modifier
                                        )
                                )
                            }
                        }
                    }
                    }

                    // Direct Branded Counterparty Quick-Jump Deck (اسنپ‌پی، دیجی‌پی، بانک مهر...)
                    item(key = "tree_root_quick_jump_deck", contentType = "quick_jump_deck") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TarazinoSectionHeader(
                                title = "دسترسی سریع به طرف‌های پرداخت",
                                subtitle = "ورود مستقیم به پرونده هر پلتفرم، بانک یا شخص",
                                icon = Icons.Default.AccountBalance,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                trailing = {
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.13f),
                                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
                                        modifier = Modifier.tarazinoPressScale(
                                            onClick = { showAddCounterpartyModalForCategory = EntityCategory.BNPL_PLATFORM }
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "افزودن زیرمجموعه جدید",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "طرف جدید",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                uiState.counterparties.forEach { cp ->
                                    val cpObs = uiState.obligations.filter { it.counterpartyId == cp.id }
                                    val cpObIds = cpObs.map { it.id }.toSet()
                                    val cpInsts = uiState.installments.filter { it.obligationId in cpObIds }
                                    val cpRem = cpInsts.sumOf { it.remainingToman }
                                    val cpTotal = cpInsts.sumOf { it.effectiveTotalToman }
                                    val cpPaid = cpInsts.sumOf { it.paidAmountToman }
                                    val cpProgress = if (cpTotal > 0L) (cpPaid.toFloat() / cpTotal.toFloat()).coerceIn(0f, 1f) else 1f
                                    val cpPendingCount = cpInsts.count { it.statusEnum != InstallmentStatus.PAID }
                                    val digitsOnly = cp.cardNumber.filter { it.isDigit() }
                                    val last4 = if (digitsOnly.length >= 4) digitsOnly.takeLast(4) else null

                                    TarazinoMiniBrandCard(
                                        name = cp.name,
                                        categoryBadgeFa = cp.categoryEnum.badgeFa,
                                        remainingToman = cpRem,
                                        progressRatio = cpProgress,
                                        pendingCount = cpPendingCount,
                                        lastFourDigits = last4,
                                        accentColor = Color(cp.avatarColorHex),
                                        currencyUnit = unit,
                                        privacyMasked = masked,
                                        onClick = { onSelectCounterparty(cp) },
                                        modifier = Modifier.testTag("subprovider_chip_${cp.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Sub-Provider (Counterparty) Modal
    if (showAddCounterpartyModalForCategory != null || editingCounterparty != null) {
        SubProviderFormDialog(
            initialEntity = editingCounterparty,
            defaultCategory = showAddCounterpartyModalForCategory ?: EntityCategory.BNPL_PLATFORM,
            onDismiss = {
                showAddCounterpartyModalForCategory = null
                editingCounterparty = null
            },
            onSave = { entity ->
                onSaveCounterparty(entity)
                showAddCounterpartyModalForCategory = null
                editingCounterparty = null
            }
        )
    }

    // Quick Edit Obligation Details Modal (ویرایش سریع پرونده وام / خرید)
    editingObligation?.let { ob ->
        EditObligationDetailsModal(
            obligation = ob,
            counterparties = uiState.counterparties,
            loanCategories = uiState.loanCategories,
            onCreateCustomLoanCategory = { name, colorHex, iconKey, baseCat, onCreated ->
                onSaveLoanCategory(0L, name, colorHex, iconKey, baseCat, onCreated)
            },
            onDismiss = { editingObligation = null },
            onSave = { updatedOb ->
                onUpdateObligationDetails(updatedOb)
                editingObligation = null
            }
        )
    }

    // Custom Loan & Installment Categories Manager Modal
    if (showLoanCategoryManagerDialog) {
        com.example.ui.components.LoanCategoryManagerDialog(
            categories = uiState.loanCategories,
            obligations = uiState.obligations,
            installments = uiState.installments,
            currencyUnit = unit,
            privacyMasked = masked,
            onDismiss = { showLoanCategoryManagerDialog = false },
            onSaveCategory = { draftId, name, colorHex, iconKey, baseCat ->
                onSaveLoanCategory(draftId, name, colorHex, iconKey, baseCat, null)
            },
            onDeleteOrResetCategory = { cat ->
                val currentFilter = selectedLiabilityFilter
                if (currentFilter is com.example.domain.ActiveLiabilityFilterSelection.CustomCategory &&
                    currentFilter.categoryId == cat.id &&
                    cat.id > 0L
                ) {
                    selectedLiabilityFilter = com.example.domain.ActiveLiabilityFilterSelection.All
                }
                onDeleteOrResetLoanCategory(cat.id, cat.name)
            }
        )
    }

    // Visual Jalali Active Loans Payment & Due Milestones Calendar Modal
    if (showLoanCalendarDialog) {
        com.example.ui.components.VisualJalaliLoanCalendarDialog(
            obligations = uiState.obligations,
            installments = uiState.installments,
            counterparties = uiState.counterparties,
            loanCategories = uiState.loanCategories,
            debtPayoffGoals = uiState.debtPayoffGoals,
            currencyUnit = unit,
            privacyMasked = masked,
            onQuickPayInstallment = onQuickPayInstallment,
            onOpenObligationInTree = { ob ->
                val cp = uiState.counterparties.find { it.id == ob.counterpartyId }
                onSelectObligation(ob, cp?.categoryEnum)
            },
            onDismiss = { showLoanCalendarDialog = false }
        )
    }

    // Detailed Payment History & Receipt Notes Modal
    if (showPaymentHistoryDialog) {
        com.example.ui.components.PaymentHistoryLogFullScreenDialog(
            installments = uiState.installments,
            obligations = uiState.obligations,
            counterparties = uiState.counterparties,
            loanCategories = uiState.loanCategories,
            currencyUnit = unit,
            privacyMasked = masked,
            onUpdateReceiptDetails = onUpdateInstallmentReceiptDetails,
            onShowToast = onShowToast,
            onOpenObligation = { ob ->
                val cp = uiState.counterparties.find { it.id == ob.counterpartyId }
                onSelectObligation(ob, cp?.categoryEnum)
            },
            onDismiss = { showPaymentHistoryDialog = false }
        )
    }

    // Interactive Debt Payoff Milestones Timeline Modal
    if (showDebtTimelineDialog) {
        com.example.ui.components.DebtPayoffMilestonesTimelineModal(
            obligations = uiState.obligations,
            installments = uiState.installments,
            counterparties = uiState.counterparties,
            loanCategories = uiState.loanCategories,
            currencyUnit = unit,
            privacyMasked = masked,
            onQuickPayInstallment = onQuickPayInstallment,
            onOpenObligation = { ob ->
                val cp = uiState.counterparties.find { it.id == ob.counterpartyId }
                onSelectObligation(ob, cp?.categoryEnum)
            },
            onDismiss = { showDebtTimelineDialog = false }
        )
    }

    // 1-Tap Custom Color Tag & Custom Label Quick Editor Dialog
    colorTaggingObligation?.let { ob ->
        com.example.ui.components.LoanColorTagEditorDialog(
            obligation = ob,
            onDismiss = { colorTaggingObligation = null },
            onSave = { scope, label, colorHex ->
                onUpdateObligationColorTag(ob, scope, label, colorHex)
                colorTaggingObligation = null
            }
        )
    }

    // Granular Per-Installment Edit & Settlement Modal
    editingInstallment?.let { inst ->
        GranularInstallmentEditModal(
            installment = inst,
            currencyUnit = unit,
            onDismiss = { editingInstallment = null },
            onSave = { title, baseAmt, dueDate, paidAmt, fee, disc, paidDate, code, note ->
                onDetailedInstallmentUpdate(
                    inst,
                    title,
                    baseAmt,
                    dueDate,
                    paidAmt,
                    fee,
                    disc,
                    paidDate,
                    code,
                    note
                )
                editingInstallment = null
            },
            onDelete = {
                onDeleteSingleInstallment(inst.id, inst.title)
                editingInstallment = null
            }
        )
    }

    // Add Single Custom Installment Row Modal
    addingCustomInstallmentToObligation?.let { ob ->
        val existingCount = uiState.installments.count { it.obligationId == ob.id }
        AddSingleCustomInstallmentModal(
            obligation = ob,
            nextInstallmentNumber = existingCount + 1,
            currencyUnit = unit,
            onDismiss = { addingCustomInstallmentToObligation = null },
            onAdd = { title, dueDate, amount, isPaid, note ->
                onAddSingleCustomInstallment(
                    ob.id,
                    existingCount + 1,
                    title,
                    dueDate,
                    amount,
                    isPaid,
                    note
                )
                addingCustomInstallmentToObligation = null
            }
        )
    }

    // Add Running Ledger Sub-Record Modal
    addingSubRecordToObligation?.let { ob ->
        AddSubRecordDialog(
            obligation = ob,
            currencyUnit = unit,
            onDismiss = { addingSubRecordToObligation = null },
            onSave = { sub ->
                onAddSubRecord(ob, sub)
                addingSubRecordToObligation = null
            }
        )
    }
}

@Composable
private fun BreadcrumbPill(
    text: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        },
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        TarazinoAutoSizeText(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            color = if (isActive) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            minFontSize = 9.5.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun categoryIcon(category: EntityCategory): ImageVector = when (category) {
    EntityCategory.BNPL_PLATFORM -> Icons.Default.ShoppingBag
    EntityCategory.BANK -> Icons.Default.AccountBalance
    EntityCategory.INSTITUTION -> Icons.Default.HomeWork
    EntityCategory.PERSON -> Icons.Default.Groups
}

private fun categoryShortHintFa(category: EntityCategory): String = when (category) {
    EntityCategory.BNPL_PLATFORM -> "اسنپ‌پی، دیجی‌پی، تارا..."
    EntityCategory.BANK -> "بانک مهر، بلو، ملی..."
    EntityCategory.INSTITUTION -> "صندوق خانگی و شرکتی"
    EntityCategory.PERSON -> "اجاره، چک و اشخاص"
}

@Composable
private fun CategoryBentoTile(
    category: EntityCategory,
    subProvidersCount: Int,
    obligationsCount: Int,
    installments: List<InstallmentEntity>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onOpenCategoryFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(category.defaultColorHex)
    val totalPayable = installments.sumOf { it.effectiveTotalToman }
    val totalPaid = installments.sumOf { it.paidAmountToman }
    val totalRem = installments.sumOf { it.remainingToman }
    val progress = if (totalPayable > 0L) {
        (totalPaid.toFloat() / totalPayable.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val displayAmount = if (currencyUnit == CurrencyUnit.RIAL) totalRem * 10L else totalRem

    TarazinoGlassCard(
        cornerRadius = 22.dp,
        onClick = onOpenCategoryFolder,
        modifier = modifier.testTag("parent_category_card_${category.name}")
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TarazinoIconBadge(
                        icon = categoryIcon(category),
                        accentColor = accent,
                        size = 38.dp,
                        iconSize = 19.dp,
                        cornerRadius = 12.dp
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    TarazinoStatusPill(
                        text = "${PersianCurrencyEngine.toPersianDigits(obligationsCount.toString())} پرونده",
                        accentColor = accent
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TarazinoAutoSizeText(
                    text = category.badgeFa,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    minFontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                TarazinoAutoSizeText(
                    text = categoryShortHintFa(category),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    minFontSize = 8.5.sp,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                TarazinoAutoSizeText(
                    text = PersianCurrencyEngine.formatCompactAmount(
                        amountToman = totalRem,
                        unit = currencyUnit,
                        includeUnit = true,
                        privacyMasked = privacyMasked
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    maxLines = 1,
                    minFontSize = 8.5.sp,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                TarazinoLuminousProgressBar(
                    progress = progress,
                    color = accent,
                    height = 5.5.dp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TarazinoAutoSizeText(
                        text = "${PersianCurrencyEngine.toPersianDigits(subProvidersCount.toString())} زیرمجموعه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minFontSize = 8.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${PersianCurrencyEngine.toPersianDigits((progress * 100).toInt().toString())}٪",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CounterpartyQuickDeckCard(
    counterparty: CounterpartyEntity,
    remainingToman: Long,
    pendingCount: Int,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(counterparty.avatarColorHex)
    val displayAmount = if (currencyUnit == CurrencyUnit.RIAL) remainingToman * 10L else remainingToman

    TarazinoGlassCard(
        cornerRadius = 18.dp,
        accentBorderColor = accent.copy(alpha = 0.45f),
        onClick = onClick,
        modifier = Modifier
            .width(154.dp)
            .testTag("subprovider_chip_${counterparty.id}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CounterpartyMonogramAvatar(
                    name = counterparty.name,
                    color = accent,
                    size = 36.dp
                )
                if (pendingCount > 0) {
                    TarazinoStatusPill(
                        text = "${PersianCurrencyEngine.toPersianDigits(pendingCount.toString())} باز",
                        accentColor = accent
                    )
                } else {
                    TarazinoStatusPill(
                        text = "تسویه",
                        accentColor = LocalTarazinoColors.current.positive
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            TarazinoAutoSizeText(
                text = counterparty.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                minFontSize = 9.5.sp,
                modifier = Modifier.fillMaxWidth()
            )
            TarazinoAutoSizeText(
                text = counterparty.categoryEnum.badgeFa,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                minFontSize = 8.5.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            TarazinoAutoSizeText(
                text = PersianCurrencyEngine.formatCompactAmount(
                    amountToman = remainingToman,
                    unit = currencyUnit,
                    includeUnit = true,
                    privacyMasked = privacyMasked
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                minFontSize = 8.5.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SubProviderFolderCard(
    counterparty: CounterpartyEntity,
    obligations: List<ObligationEntity>,
    installments: List<InstallmentEntity>,
    currencyUnit: com.example.core.CurrencyUnit,
    privacyMasked: Boolean,
    onClickProvider: () -> Unit,
    onAddPurchaseHere: () -> Unit,
    onOpenA4Report: () -> Unit
) {
    val accent = Color(counterparty.avatarColorHex)
    val obIds = obligations.map { it.id }.toSet()
    val cpInst = installments.filter { it.obligationId in obIds }
    val totalPayable = cpInst.sumOf { it.effectiveTotalToman }
    val totalPaid = cpInst.sumOf { it.paidAmountToman }
    val totalRem = cpInst.sumOf { it.remainingToman }
    val pendingInstCount = cpInst.count { it.statusEnum != InstallmentStatus.PAID }

    TarazinoGlassCard(
        cornerRadius = 22.dp,
        accentBorderColor = accent,
        onClick = onClickProvider,
        modifier = Modifier.testTag("subprovider_folder_card_${counterparty.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CounterpartyMonogramAvatar(
                        name = counterparty.name,
                        color = accent,
                        size = 46.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        TarazinoAutoSizeText(
                            text = counterparty.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            minFontSize = 11.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TarazinoAutoSizeText(
                            text = "${counterparty.categoryEnum.badgeFa} • ${PersianCurrencyEngine.toPersianDigits(obligations.size.toString())} پرونده (${PersianCurrencyEngine.toPersianDigits(pendingInstCount.toString())} باز)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.widthIn(max = 148.dp)
                ) {
                    FormattedMoneyText(
                        amountToman = totalRem,
                        unit = currencyUnit,
                        privacyMasked = privacyMasked,
                        style = MaterialTheme.typography.titleSmall,
                        numberColor = accent,
                        textAlign = TextAlign.End
                    )
                    TarazinoAutoSizeText(
                        text = "مانده این زیرمجموعه",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minFontSize = 8.sp,
                        textAlign = TextAlign.End
                    )
                }
            }

            if (obligations.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    obligations.forEach { ob ->
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = ob.title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (totalPayable > 0L) {
                Spacer(modifier = Modifier.height(12.dp))
                val ratio = (totalPaid.toFloat() / totalPayable.toFloat()).coerceIn(0f, 1f)
                TarazinoLuminousProgressBar(
                    progress = ratio,
                    color = accent,
                    height = 6.5.dp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onAddPurchaseHere,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    TarazinoAutoSizeText(
                        text = "ثبت قسط",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        minFontSize = 9.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                OutlinedButton(
                    onClick = onOpenA4Report,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = "گزارش A4 این زیرمجموعه",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "A4",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
                TextButton(
                    onClick = onClickProvider,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "اقساط ‹",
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
private fun SubProviderDetailHubHeaderCard(
    counterparty: CounterpartyEntity,
    obligationsCount: Int,
    installments: List<InstallmentEntity>,
    currencyUnit: com.example.core.CurrencyUnit,
    privacyMasked: Boolean,
    onCopyText: (String, String) -> Unit,
    onAddPurchaseForProvider: () -> Unit,
    onEditProvider: () -> Unit,
    onDeleteProvider: () -> Unit,
    onExportA4: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val accent = Color(counterparty.avatarColorHex)
    val totalRem = installments.sumOf { it.remainingToman }
    val totalPaid = installments.sumOf { it.paidAmountToman }

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = accent
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CounterpartyMonogramAvatar(
                        name = counterparty.name,
                        color = accent,
                        size = 48.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        TarazinoAutoSizeText(
                            text = counterparty.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            minFontSize = 13.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TarazinoAutoSizeText(
                            text = "${counterparty.categoryEnum.labelFa} • ${counterparty.priorityEnum.labelFa}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            maxLines = 1,
                            minFontSize = 9.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onEditProvider, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش زیرمجموعه",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = onDeleteProvider, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف زیرمجموعه",
                            tint = ext.danger,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            if (counterparty.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = counterparty.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TarazinoAutoSizeText(
                            text = "مانده بدهی در ${counterparty.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FormattedMoneyText(
                            amountToman = totalRem,
                            unit = currencyUnit,
                            privacyMasked = privacyMasked,
                            style = MaterialTheme.typography.titleSmall,
                            numberColor = accent
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = ext.positive.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TarazinoAutoSizeText(
                            text = "پرداخت‌شده تا امروز",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FormattedMoneyText(
                            amountToman = totalPaid,
                            unit = currencyUnit,
                            privacyMasked = privacyMasked,
                            style = MaterialTheme.typography.titleSmall,
                            numberColor = ext.positive
                        )
                    }
                }
            }

            if (counterparty.cardNumber.isNotBlank() || counterparty.shebaNumber.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    if (counterparty.cardNumber.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.55f else 0.7f),
                            border = BorderStroke(
                                1.dp,
                                Brush.horizontalGradient(
                                    listOf(accent.copy(alpha = 0.55f), ext.cardBorderTop)
                                )
                            ),
                            modifier = Modifier.tarazinoPressScale(
                                scaleDown = 0.95f,
                                onClick = { onCopyText("شماره کارت ${counterparty.name}", counterparty.cardNumber) }
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CreditCard,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = PersianCurrencyEngine.isolateLtr(
                                        PersianCurrencyEngine.toPersianDigits(
                                            PersianCurrencyEngine.formatCardNumber(counterparty.cardNumber)
                                        )
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "کپی شماره کارت",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    if (counterparty.shebaNumber.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.55f else 0.7f),
                            border = BorderStroke(
                                1.dp,
                                Brush.horizontalGradient(
                                    listOf(ext.positive.copy(alpha = 0.55f), ext.cardBorderTop)
                                )
                            ),
                            modifier = Modifier.tarazinoPressScale(
                                scaleDown = 0.95f,
                                onClick = { onCopyText("شماره شبا ${counterparty.name}", counterparty.shebaNumber) }
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = ext.positive,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = PersianCurrencyEngine.isolateLtr(
                                        PersianCurrencyEngine.formatSheba(counterparty.shebaNumber)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "کپی شماره شبا",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddPurchaseForProvider,
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("provider_add_obligation_btn")
                ) {
                    Icon(imageVector = Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    TarazinoAutoSizeText(
                        text = "ثبت خرید / قسط",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        minFontSize = 9.5.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                OutlinedButton(
                    onClick = onExportA4,
                    shape = RoundedCornerShape(13.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(0.95f)
                ) {
                    Icon(imageVector = Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    TarazinoAutoSizeText(
                        text = "گزارش A4",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        minFontSize = 9.5.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }
}

@Composable
private fun ObligationSummaryRowCard(
    obligation: ObligationEntity,
    counterparty: CounterpartyEntity?,
    installments: List<InstallmentEntity>,
    currencyUnit: com.example.core.CurrencyUnit,
    privacyMasked: Boolean,
    loanCategories: List<com.example.data.LoanCategoryEntity>,
    onOpenDetail: () -> Unit,
    onEditObligation: () -> Unit,
    onEditColorTag: () -> Unit = {},
    onOpenA4: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val totalPayable = installments.sumOf { it.effectiveTotalToman }
    val totalPaid = installments.sumOf { it.paidAmountToman }
    val totalRem = installments.sumOf { it.remainingToman }
    val paidCount = installments.count { it.statusEnum == InstallmentStatus.PAID }
    val totalCount = installments.size.coerceAtLeast(1)
    val progress = if (totalPayable > 0L) {
        (totalPaid.toFloat() / totalPayable.toFloat()).coerceIn(0f, 1f)
    } else 1f
    val nextUnpaid = installments
        .filter { it.statusEnum != InstallmentStatus.PAID }
        .minByOrNull { it.dueDateJalali }
    val resolvedLoanCategory = remember(obligation.id, obligation.customCategoryId, obligation.title, obligation.category, loanCategories) {
        com.example.domain.LoanCustomCategoryEngine.resolveCategoryForObligation(obligation, loanCategories)
    }
    val resolvedColorTag = remember(obligation.id, obligation.ownershipScope, obligation.customTagLabel, obligation.customTagColorHex) {
        com.example.domain.LoanColorTagEngine.resolveTag(obligation)
    }
    val tagAccent = Color(resolvedColorTag.colorHex)
    val cardAccentColor = if (
        resolvedColorTag.isExplicitCustomColor ||
        resolvedColorTag.scope != com.example.data.LoanOwnershipScope.PERSONAL
    ) tagAccent else Color(resolvedLoanCategory.colorHex)
    val cpAccent = Color(counterparty?.avatarColorHex ?: resolvedLoanCategory.colorHex)

    TarazinoGlassCard(
        cornerRadius = 20.dp,
        accentBorderColor = cardAccentColor.copy(alpha = 0.44f),
        onClick = onOpenDetail,
        modifier = Modifier.testTag("obligation_row_card_${obligation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Instant-glance color tag edge bar (Personal / Business / Shared / Custom)
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(tagAccent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CounterpartyMonogramAvatar(
                        name = counterparty?.name ?: obligation.title,
                        color = cpAccent,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        TarazinoAutoSizeText(
                            text = obligation.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            minFontSize = 11.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TarazinoAutoSizeText(
                            text = "${counterparty?.name ?: "طرف‌حساب"} • ${PersianCurrencyEngine.toPersianDigits(paidCount.toString())} از ${PersianCurrencyEngine.toPersianDigits(totalCount.toString())} قسط تسویه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            com.example.ui.components.LoanColorTagBadge(
                                tag = resolvedColorTag,
                                compact = true,
                                showEditCue = true,
                                onClick = onEditColorTag,
                                modifier = Modifier.testTag("obligation_color_tag_badge_${obligation.id}")
                            )
                            com.example.ui.components.LoanCategoryColorBadge(
                                category = resolvedLoanCategory,
                                compact = true
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.widthIn(max = 148.dp)
                ) {
                    FormattedMoneyText(
                        amountToman = totalRem,
                        unit = currencyUnit,
                        privacyMasked = privacyMasked,
                        style = MaterialTheme.typography.titleSmall,
                        numberColor = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = "مانده تعهد",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TarazinoLuminousProgressBar(
                progress = progress,
                color = MaterialTheme.colorScheme.primary,
                height = 6.5.dp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (nextUnpaid != null) {
                    TarazinoAutoSizeText(
                        text = "قسط بعدی: ${PersianCurrencyEngine.isolateLtr(PersianCurrencyEngine.toPersianDigits(nextUnpaid.dueDateJalali))} (${
                            PersianCurrencyEngine.formatAmount(
                                nextUnpaid.remainingToman,
                                currencyUnit,
                                privacyMasked = privacyMasked
                            )
                        })",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.warning,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        minFontSize = 8.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    TarazinoStatusPill(
                        text = "تسویه کامل",
                        accentColor = ext.positive,
                        icon = Icons.Default.CheckCircle
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEditObligation, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش سریع پرونده",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onOpenA4, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "جدول اقساط A4",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = "قسط‌ها ‹",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun ObligationGranularHeaderCard(
    obligation: ObligationEntity,
    counterparty: CounterpartyEntity?,
    installments: List<InstallmentEntity>,
    currencyUnit: com.example.core.CurrencyUnit,
    privacyMasked: Boolean,
    loanCategories: List<com.example.data.LoanCategoryEntity>,
    onEditObligation: () -> Unit,
    onEditColorTag: () -> Unit = {},
    onAddCustomInstallment: () -> Unit,
    onAddSubRecord: () -> Unit,
    onExportA4: () -> Unit,
    onDeleteObligation: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val totalPayable = installments.sumOf { it.effectiveTotalToman }
    val totalPaid = installments.sumOf { it.paidAmountToman }
    val totalRem = installments.sumOf { it.remainingToman }
    val paidCount = installments.count { it.statusEnum == InstallmentStatus.PAID }
    val resolvedLoanCategory = remember(obligation.id, obligation.customCategoryId, obligation.title, obligation.category, loanCategories) {
        com.example.domain.LoanCustomCategoryEngine.resolveCategoryForObligation(obligation, loanCategories)
    }
    val resolvedColorTag = remember(obligation.id, obligation.ownershipScope, obligation.customTagLabel, obligation.customTagColorHex) {
        com.example.domain.LoanColorTagEngine.resolveTag(obligation)
    }
    val cpAccent = Color(
        if (resolvedColorTag.isExplicitCustomColor || resolvedColorTag.scope != com.example.data.LoanOwnershipScope.PERSONAL) {
            resolvedColorTag.colorHex
        } else {
            resolvedLoanCategory.colorHex
        }
    )

    TarazinoGlassCard(
        cornerRadius = 24.dp,
        accentBorderColor = cpAccent
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CounterpartyMonogramAvatar(
                        name = counterparty?.name ?: obligation.title,
                        color = cpAccent,
                        size = 44.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        TarazinoAutoSizeText(
                            text = obligation.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            minFontSize = 13.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TarazinoAutoSizeText(
                            text = "${counterparty?.name ?: "طرف‌حساب"} • ${obligation.categoryEnum.shortLabelFa}",
                            style = MaterialTheme.typography.labelMedium,
                            color = cpAccent,
                            maxLines = 1,
                            minFontSize = 9.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            com.example.ui.components.LoanColorTagBadge(
                                tag = resolvedColorTag,
                                compact = false,
                                showEditCue = true,
                                onClick = onEditColorTag,
                                modifier = Modifier.testTag("detail_obligation_color_tag_badge")
                            )
                            com.example.ui.components.LoanCategoryColorBadge(
                                category = resolvedLoanCategory,
                                compact = true,
                                onClick = onEditObligation
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onEditObligation, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "ویرایش مشخصات پرونده",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onExportA4, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "چاپ جدول اقساط A4",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDeleteObligation, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف پرونده",
                            tint = ext.danger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (obligation.notes.isNotBlank() || obligation.trackingOrCheckCode.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = listOfNotNull(
                        obligation.trackingOrCheckCode.takeIf { it.isNotBlank() }?.let { "کد چک/پیگیری: $it" },
                        obligation.notes.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TarazinoAutoSizeText(
                            text = "مانده این پرونده",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        FormattedMoneyText(
                            amountToman = totalRem,
                            unit = currencyUnit,
                            privacyMasked = privacyMasked,
                            style = MaterialTheme.typography.titleSmall,
                            numberColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = ext.positive.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.positive.copy(alpha = 0.28f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        TarazinoAutoSizeText(
                            text = "پرداخت‌شده (${PersianCurrencyEngine.toPersianDigits(paidCount.toString())} از ${PersianCurrencyEngine.toPersianDigits(installments.size.toString())})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            minFontSize = 8.5.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        FormattedMoneyText(
                            amountToman = totalPaid,
                            unit = currencyUnit,
                            privacyMasked = privacyMasked,
                            style = MaterialTheme.typography.titleSmall,
                            numberColor = ext.positive
                        )
                    }
                }
            }

            if (totalPayable > 0L) {
                Spacer(modifier = Modifier.height(12.dp))
                TarazinoLuminousProgressBar(
                    progress = (totalPaid.toFloat() / totalPayable.toFloat()).coerceIn(0f, 1f),
                    color = MaterialTheme.colorScheme.primary,
                    height = 7.dp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAddCustomInstallment,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    TarazinoAutoSizeText(
                        text = "افزودن ردیف قسط",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        minFontSize = 9.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                OutlinedButton(
                    onClick = onAddSubRecord,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    TarazinoAutoSizeText(
                        text = "ریزتراکنش دفتری",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        minFontSize = 9.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }
}

@Composable
private fun GranularInstallmentItemCard(
    installment: InstallmentEntity,
    currencyUnit: com.example.core.CurrencyUnit,
    privacyMasked: Boolean,
    isBatchChecked: Boolean,
    onToggleBatchCheck: () -> Unit,
    onQuickPay: () -> Unit,
    onEditInstallment: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val statusColor = Color(installment.statusEnum.colorHex)
    val isPaid = installment.statusEnum == InstallmentStatus.PAID

    TarazinoGlassCard(
        cornerRadius = 18.dp,
        accentBorderColor = if (isBatchChecked) ext.positive else statusColor,
        containerColor = if (isBatchChecked) {
            ext.positive.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        onClick = onEditInstallment,
        modifier = Modifier.testTag("granular_installment_card_${installment.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Left/Start Status Accent Rail
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(if (isBatchChecked) ext.positive else statusColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!isPaid) {
                            Checkbox(
                                checked = isBatchChecked,
                                onCheckedChange = { onToggleBatchCheck() },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("batch_check_inst_${installment.id}")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(statusColor.copy(alpha = 0.16f))
                                .border(0.8.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                        ) {
                            Text(
                                text = PersianCurrencyEngine.toPersianDigits(installment.installmentNumber.toString()),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            TarazinoAutoSizeText(
                                text = installment.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                minFontSize = 10.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                            TarazinoAutoSizeText(
                                text = "سررسید: ${PersianCurrencyEngine.toPersianDigits(installment.dueDateJalali)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                minFontSize = 8.5.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    TarazinoStatusPill(
                        text = installment.statusEnum.labelFa,
                        accentColor = statusColor
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FormattedMoneyText(
                            amountToman = installment.effectiveTotalToman,
                            unit = currencyUnit,
                            privacyMasked = privacyMasked,
                            style = MaterialTheme.typography.titleSmall,
                            numberColor = MaterialTheme.colorScheme.onSurface
                        )
                        if (installment.paidAmountToman > 0L && !isPaid) {
                            TarazinoAutoSizeText(
                                text = "پرداخت جزئی: ${
                                    PersianCurrencyEngine.formatAmount(
                                        installment.paidAmountToman,
                                        currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                } • مانده: ${
                                    PersianCurrencyEngine.formatAmount(
                                        installment.remainingToman,
                                        currencyUnit,
                                        privacyMasked = privacyMasked
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.info,
                                maxLines = 2,
                                minFontSize = 8.5.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (installment.trackingCode.isNotBlank()) {
                            TarazinoAutoSizeText(
                                text = "کد رهگیری: ${
                                    PersianCurrencyEngine.isolateLtr(
                                        PersianCurrencyEngine.toPersianDigits(installment.trackingCode)
                                    )
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                minFontSize = 8.5.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = onEditInstallment,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("ویرایش", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }

                        if (!isPaid) {
                            Button(
                                onClick = onQuickPay,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.positive),
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                                modifier = Modifier.testTag("tree_quick_pay_${installment.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = ext.onPositive,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "تسویه",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.onPositive,
                                    maxLines = 1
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
private fun EditObligationDetailsModal(
    obligation: ObligationEntity,
    counterparties: List<CounterpartyEntity>,
    loanCategories: List<com.example.data.LoanCategoryEntity>,
    onCreateCustomLoanCategory: (
        name: String,
        colorHex: Long,
        iconKey: com.example.data.LoanCategoryIconKey,
        baseCategory: ObligationCategory,
        onCreated: (com.example.data.LoanCategoryEntity) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ObligationEntity) -> Unit
) {
    var title by remember { mutableStateOf(obligation.title) }
    var selectedCounterpartyId by remember { mutableLongStateOf(obligation.counterpartyId) }
    var selectedCategory by remember { mutableStateOf(obligation.categoryEnum) }
    var selectedCustomCategoryId by remember {
        mutableStateOf<Long?>(
            obligation.customCategoryId
                ?: com.example.domain.LoanCustomCategoryEngine
                    .resolveCategoryForObligation(obligation, loanCategories)
                    .id
        )
    }
    var showInlineCreateCategoryDialog by remember { mutableStateOf(false) }
    var selectedPriority by remember { mutableStateOf(obligation.priorityEnum) }
    var trackingOrCheckCode by remember { mutableStateOf(obligation.trackingOrCheckCode) }
    var notes by remember { mutableStateOf(obligation.notes) }
    val initialResolvedTag = remember(obligation) { com.example.domain.LoanColorTagEngine.resolveTag(obligation) }
    var selectedOwnershipScope by remember { mutableStateOf(initialResolvedTag.scope) }
    var customTagLabel by remember { mutableStateOf(obligation.customTagLabel) }
    var customTagColorHex by remember { mutableLongStateOf(initialResolvedTag.colorHex) }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 460.dp)
                .imePadding()
                .padding(vertical = 12.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "edit_obligation_form") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ویرایش مشخصات پرونده وام / خرید",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان پرونده / خرید اقساطی") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("طرف پرداخت / زیرمجموعه:", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    counterparties.forEach { cp ->
                        FilterChip(
                            selected = selectedCounterpartyId == cp.id,
                            onClick = { selectedCounterpartyId = cp.id },
                            label = { Text(cp.name, maxLines = 1) }
                        )
                    }
                }

                Text("برچسب رنگی و دسته‌بندی سفارشی:", style = MaterialTheme.typography.labelMedium)
                com.example.ui.components.LoanCategoryPickerRow(
                    categories = loanCategories,
                    selectedCategoryId = selectedCustomCategoryId,
                    onSelectCategory = { cat ->
                        selectedCustomCategoryId = cat.id
                    },
                    onOpenCreateCustomCategory = { showInlineCreateCategoryDialog = true }
                )

                com.example.ui.components.LoanColorTagInlinePicker(
                    selectedScope = selectedOwnershipScope,
                    customLabel = customTagLabel,
                    selectedColorHex = customTagColorHex,
                    onSelectScope = { selectedOwnershipScope = it },
                    onChangeCustomLabel = { customTagLabel = it },
                    onSelectColorHex = { customTagColorHex = it }
                )

                Text("نوع تعهد:", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    ObligationCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.shortLabelFa, maxLines = 1) }
                        )
                    }
                }

                Text("سطح اولویت اخلاقی / اعتباری:", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    TrustPriority.entries.forEach { prio ->
                        FilterChip(
                            selected = selectedPriority == prio,
                            onClick = { selectedPriority = prio },
                            label = { Text(prio.labelFa, maxLines = 1) }
                        )
                    }
                }

                OutlinedTextField(
                    value = trackingOrCheckCode,
                    onValueChange = { trackingOrCheckCode = it },
                    label = { Text("شناسه چک صیادی / شماره قرارداد (اختیاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("یادداشت پرونده") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onSave(
                                    obligation.copy(
                                        title = title.trim(),
                                        counterpartyId = selectedCounterpartyId,
                                        category = selectedCategory.name,
                                        trustPriority = selectedPriority.name,
                                        trackingOrCheckCode = trackingOrCheckCode.trim(),
                                        notes = notes.trim(),
                                        customCategoryId = selectedCustomCategoryId,
                                        ownershipScope = selectedOwnershipScope.name,
                                        customTagLabel = com.example.domain.LoanColorTagEngine.sanitizeTagLabel(customTagLabel),
                                        customTagColorHex = com.example.domain.LoanColorTagEngine.sanitizeOpaqueColor(customTagColorHex)
                                    )
                                )
                            }
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        TarazinoAutoSizeText(
                            text = "ذخیره تغییرات پرونده",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            minFontSize = 9.5.sp
                        )
                    }
                }
                }
                }
            }
        }
    }

    if (showInlineCreateCategoryDialog) {
        com.example.ui.components.LoanCategoryEditorDialog(
            initialCategory = null,
            existingCategories = loanCategories,
            onDismiss = { showInlineCreateCategoryDialog = false },
            onSave = { _, name, colorHex, iconKey, baseCat ->
                onCreateCustomLoanCategory(name, colorHex, iconKey, baseCat) { created ->
                    selectedCustomCategoryId = created.id
                }
            }
        )
    }
}

@Composable
private fun GranularInstallmentEditModal(
    installment: InstallmentEntity,
    currencyUnit: com.example.core.CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (
        customTitle: String,
        customBaseAmountToman: Long,
        customDueDateJalali: String,
        paidAmountToman: Long,
        lateFeeToman: Long,
        discountToman: Long,
        paidDateJalali: String,
        trackingCode: String,
        note: String
    ) -> Unit,
    onDelete: () -> Unit
) {
    var customTitle by remember { mutableStateOf(installment.title) }
    var customBaseAmount by remember { mutableLongStateOf(installment.amountToman) }
    var customDueDate by remember { mutableStateOf(installment.dueDateJalali) }
    var paidAmount by remember { mutableLongStateOf(installment.paidAmountToman) }
    var lateFee by remember { mutableLongStateOf(installment.lateFeeToman) }
    var discount by remember { mutableLongStateOf(installment.discountToman) }
    var paidDate by remember {
        mutableStateOf(installment.paidDateJalali.ifBlank { JalaliCalendarEngine.todayJalali() })
    }
    var trackingCode by remember { mutableStateOf(installment.trackingCode) }
    var note by remember { mutableStateOf(installment.note) }

    val effectivePayable = (customBaseAmount + lateFee - discount).coerceAtLeast(0L)

    val ext = LocalTarazinoColors.current
    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .imePadding()
                .padding(vertical = 12.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "granular_inst_base_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ویرایش تفکیکی قسط ${PersianCurrencyEngine.toPersianDigits(installment.installmentNumber.toString())}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "حذف این ردیف قسط",
                            tint = ext.danger
                        )
                    }
                }

                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    label = { Text("عنوان این قسط") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                JalaliDateSelectorField(
                    labelFa = "تاریخ سررسید شمسی این قسط",
                    dateJalali = customDueDate,
                    onDateSelected = { customDueDate = it }
                )

                MoneyInputField(
                    labelFa = "مبلغ پایه این قسط",
                    amountToman = customBaseAmount,
                    currencyUnit = currencyUnit,
                    onAmountChange = { customBaseAmount = it }
                )

                HorizontalDivider()
                }
                }

                item(key = "granular_inst_payment_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "وضعیت پرداخت و تسویه قسط",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = { paidAmount = effectivePayable },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("پر کردن کل مبلغ", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                MoneyInputField(
                    labelFa = "مبلغ پرداخت‌شده تا کنون (جزئی یا کامل)",
                    amountToman = paidAmount,
                    currencyUnit = currencyUnit,
                    onAmountChange = { paidAmount = it }
                )

                // Stacked vertically with showQuickChips = false so neither MoneyInputField ever cramps or overlaps!
                MoneyInputField(
                    labelFa = "جریمه دیرکرد (اختیاری)",
                    amountToman = lateFee,
                    currencyUnit = currencyUnit,
                    showQuickChips = false,
                    onAmountChange = { lateFee = it }
                )
                MoneyInputField(
                    labelFa = "تخفیف خوش‌حسابی (اختیاری)",
                    amountToman = discount,
                    currencyUnit = currencyUnit,
                    showQuickChips = false,
                    onAmountChange = { discount = it }
                )

                JalaliDateSelectorField(
                    labelFa = "تاریخ پرداخت شمسی",
                    dateJalali = paidDate,
                    onDateSelected = { paidDate = it }
                )

                OutlinedTextField(
                    value = trackingCode,
                    onValueChange = { trackingCode = it },
                    label = { Text("کد پیگیری بانکی / شماره رسید") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("یادداشت قسط") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            onSave(
                                customTitle,
                                customBaseAmount,
                                customDueDate,
                                paidAmount,
                                lateFee,
                                discount,
                                paidDate,
                                trackingCode,
                                note
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        TarazinoAutoSizeText(
                            text = "ذخیره تغییرات قسط",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            minFontSize = 9.5.sp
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
private fun AddSingleCustomInstallmentModal(
    obligation: ObligationEntity,
    nextInstallmentNumber: Int,
    currencyUnit: com.example.core.CurrencyUnit,
    onDismiss: () -> Unit,
    onAdd: (title: String, dueDate: String, amountToman: Long, isPaid: Boolean, note: String) -> Unit
) {
    var title by remember {
        mutableStateOf("قسط ${PersianCurrencyEngine.toPersianDigits(nextInstallmentNumber.toString())} - ${obligation.title}")
    }
    var dueDate by remember { mutableStateOf(JalaliCalendarEngine.todayJalali()) }
    var amountToman by remember {
        mutableLongStateOf((obligation.netPayableToman / obligation.installmentCount.coerceAtLeast(1)).coerceAtLeast(500_000L))
    }
    var isPaid by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 460.dp)
                .imePadding()
                .padding(vertical = 12.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "add_single_inst_form") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "افزودن ردیف قسط مجزا به «${obligation.title}»",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان قسط") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                JalaliDateSelectorField(
                    labelFa = "تاریخ سررسید شمسی",
                    dateJalali = dueDate,
                    onDateSelected = { dueDate = it }
                )

                MoneyInputField(
                    labelFa = "مبلغ این قسط",
                    amountToman = amountToman,
                    currencyUnit = currencyUnit,
                    onAmountChange = { amountToman = it }
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isPaid = !isPaid }
                ) {
                    Checkbox(checked = isPaid, onCheckedChange = { isPaid = it })
                    Text("این قسط قبلاً پرداخت و تسویه شده است")
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("توضیحات (اختیاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف", maxLines = 1)
                    }
                    Button(
                        onClick = { onAdd(title, dueDate, amountToman, isPaid, note) },
                        enabled = amountToman > 0L,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        TarazinoAutoSizeText(
                            text = "افزودن به جدول اقساط",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            minFontSize = 9.5.sp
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
private fun SubProviderFormDialog(
    initialEntity: CounterpartyEntity?,
    defaultCategory: EntityCategory,
    onDismiss: () -> Unit,
    onSave: (CounterpartyEntity) -> Unit
) {
    var name by remember { mutableStateOf(initialEntity?.name ?: "") }
    var category by remember { mutableStateOf(initialEntity?.categoryEnum ?: defaultCategory) }
    var priority by remember { mutableStateOf(initialEntity?.priorityEnum ?: TrustPriority.HIGH) }
    var cardNumber by remember { mutableStateOf(initialEntity?.cardNumber ?: "") }
    var shebaNumber by remember { mutableStateOf(initialEntity?.shebaNumber ?: "") }
    var description by remember { mutableStateOf(initialEntity?.description ?: "") }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 460.dp)
                .imePadding()
                .padding(vertical = 12.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "sub_provider_form") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (initialEntity == null) "افزودن زیرمجموعه / طرف پرداخت جدید" else "ویرایش زیرمجموعه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "دسته مادر:",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    EntityCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.badgeFa, maxLines = 1) }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام زیرمجموعه", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = { Text("مثلاً: اسنپ‌پی، دیجی‌پی، تارا، بانک ملت", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = cardNumber,
                    onValueChange = { cardNumber = it },
                    label = { Text("شماره کارت ۱۶ رقمی (اختیاری)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = shebaNumber,
                    onValueChange = { shebaNumber = it },
                    label = { Text("شماره شبا ۲۴ رقمی (اختیاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات کوتاه") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onSave(
                                    CounterpartyEntity(
                                        id = initialEntity?.id ?: 0L,
                                        name = name.trim(),
                                        category = category.name,
                                        avatarColorHex = category.defaultColorHex,
                                        cardNumber = cardNumber.trim(),
                                        shebaNumber = shebaNumber.trim(),
                                        trustPriority = priority.name,
                                        description = description.trim(),
                                        createdAtJalali = initialEntity?.createdAtJalali ?: JalaliCalendarEngine.todayJalali()
                                    )
                                )
                            }
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        TarazinoAutoSizeText(
                            text = "ذخیره زیرمجموعه",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            minFontSize = 9.5.sp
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
private fun AddSubRecordDialog(
    obligation: ObligationEntity,
    currencyUnit: com.example.core.CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (LedgerSubRecordEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountToman by remember { mutableLongStateOf(1_000_000L) }
    var dateJalali by remember { mutableStateOf(JalaliCalendarEngine.todayJalali()) }
    var recordType by remember { mutableStateOf(SubRecordType.CHARGE) }
    var receiptCode by remember { mutableStateOf("") }

    TarazinoRtlDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        TarazinoGlassCard(
            cornerRadius = 26.dp,
            accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 460.dp)
                .imePadding()
                .padding(vertical = 12.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "add_sub_record_form") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "ثبت ریزتراکنش در پرونده «${obligation.title}»",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SubRecordType.entries.forEach { t ->
                        FilterChip(
                            selected = recordType == t,
                            onClick = { recordType = t },
                            label = { Text(t.labelFa, maxLines = 1) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("شرح تراکنش", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = { Text("مثلاً: خرید جدید یا واریز علی‌الحساب", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                MoneyInputField(
                    labelFa = "مبلغ تراکنش",
                    amountToman = amountToman,
                    currencyUnit = currencyUnit,
                    onAmountChange = { amountToman = it }
                )

                JalaliDateSelectorField(
                    labelFa = "تاریخ شمسی تراکنش",
                    dateJalali = dateJalali,
                    onDateSelected = { dateJalali = it }
                )

                OutlinedTextField(
                    value = receiptCode,
                    onValueChange = { receiptCode = it },
                    label = { Text("کد پیگیری / شماره رسید (اختیاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank() && amountToman > 0L) {
                                onSave(
                                    LedgerSubRecordEntity(
                                        obligationId = obligation.id,
                                        title = title.trim(),
                                        dateJalali = dateJalali,
                                        amountToman = amountToman,
                                        recordType = recordType.name,
                                        receiptCode = receiptCode.trim()
                                    )
                                )
                            }
                        },
                        enabled = title.isNotBlank() && amountToman > 0L,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text("ثبت در پرونده", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}
