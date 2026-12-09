package com.example.widget

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryIconKey
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.TarazinoDatabase
import com.example.data.TarazinoRepository
import com.example.ui.animation.AnimationController
import com.example.ui.animation.LocalAnimationController
import com.example.ui.animation.controllerOverlayTransitionLayer
import com.example.ui.animation.controllerScreenTransitionLayer
import com.example.ui.animation.rememberScreenNavigationTransition
import com.example.ui.components.budgetCategoryIconVector
import com.example.ui.theme.LocalTarazinoColors
import com.example.ui.theme.TarazinoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val QUICK_AMOUNT_PRESETS_TOMAN = listOf(
    100_000L to "+۱۰۰ هزار",
    250_000L to "+۲۵۰ هزار",
    500_000L to "+۵۰۰ هزار",
    1_000_000L to "+۱ میلیون",
    2_000_000L to "+۲ میلیون"
)

private data class UnpaidDebtQuickItem(
    val installment: InstallmentEntity,
    val obligationTitle: String,
    val relativeDueLabelFa: String
)

/**
 * Lightweight, translucent floating quick-add overlay launched directly from the Home Screen
 * Quick-Add Expense Button Widget, Pinned Home Screen Shortcut, or Quick-Log Widget.
 * Allows users to instantly record a new expense (automatically updating both the Monthly
 * Budget Category and the transaction ledger) or settle a debt payment directly over their
 * home screen without opening the full Tarazino application interface.
 */
class QuickLogWidgetActivity : ComponentActivity() {

    private var activeIntentState by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        activeIntentState = intent

        val db = TarazinoDatabase.getInstance(applicationContext)
        val repository = TarazinoRepository(applicationContext, db.tarazinoDao())
        val prefs = repository.preferencesState.value

        setContent {
            val currentIntent = activeIntentState
            val requestedMode = currentIntent
                ?.getStringExtra(TarazinoQuickLogWidgetProvider.EXTRA_QUICK_LOG_MODE)
                ?.let { runCatching { WidgetQuickLogMode.valueOf(it) }.getOrNull() }
                ?: WidgetQuickLogMode.EXPENSE

            val initialPresetTitle = currentIntent
                ?.getStringExtra(TarazinoQuickAddExpenseButtonWidgetProvider.EXTRA_PRESET_TITLE)
                .orEmpty()
            val initialPresetAmount = currentIntent
                ?.getLongExtra(TarazinoQuickAddExpenseButtonWidgetProvider.EXTRA_PRESET_AMOUNT_TOMAN, 0L)
                ?: 0L
            val initialPresetCategory = currentIntent
                ?.getStringExtra(TarazinoQuickAddExpenseButtonWidgetProvider.EXTRA_PRESET_CATEGORY_KEY)
                ?.let { runCatching { BudgetCategoryIconKey.valueOf(it) }.getOrNull() }

            TarazinoTheme(
                themeMode = prefs.themeMode,
                fontScale = prefs.fontScale,
                followSystemDarkMode = prefs.followSystemDarkMode,
                preferredDarkThemeMode = prefs.preferredDarkThemeMode,
                preferredLightThemeMode = prefs.preferredLightThemeMode
            ) {
                QuickLogOverlaySheet(
                    initialMode = requestedMode,
                    initialPresetTitle = initialPresetTitle,
                    initialPresetAmountToman = initialPresetAmount,
                    initialPresetCategory = initialPresetCategory,
                    repository = repository,
                    dao = db.tarazinoDao(),
                    onCompleted = { messageFa ->
                        TarazinoQuickLogWidgetProvider.requestRefreshAll(applicationContext)
                        TarazinoQuickAddExpenseButtonWidgetProvider.requestRefreshAll(applicationContext)
                        Toast.makeText(applicationContext, messageFa, Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        activeIntentState = intent
    }
}

@Composable
private fun QuickLogOverlaySheet(
    initialMode: WidgetQuickLogMode,
    initialPresetTitle: String = "",
    initialPresetAmountToman: Long = 0L,
    initialPresetCategory: BudgetCategoryIconKey? = null,
    repository: TarazinoRepository,
    dao: com.example.data.TarazinoDao,
    onCompleted: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalTarazinoColors.current
    val tealAccent = ext.positive
    val goldAccent = MaterialTheme.colorScheme.secondary
    val scope = rememberCoroutineScope()

    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var expenseTitle by remember(initialPresetTitle) { mutableStateOf(initialPresetTitle) }
    var amountInputText by remember(initialPresetAmountToman) {
        mutableStateOf(if (initialPresetAmountToman > 0L) initialPresetAmountToman.toString() else "")
    }
    var selectedBudgetCategory by remember(initialPresetCategory, initialPresetTitle) {
        mutableStateOf(
            initialPresetCategory ?: QuickLogWidgetEngine.inferBudgetCategoryIconKey(initialPresetTitle)
        )
    }
    var markExpenseAsPaid by remember { mutableStateOf(true) }
    var noteText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var unpaidItems by remember { mutableStateOf<List<UnpaidDebtQuickItem>>(emptyList()) }
    var selectedInstallmentId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val today = JalaliCalendarEngine.todayJalali()
            val obsMap = dao.getAllObligationsOnce()
                .filter { !it.categoryEnum.isReceivable }
                .associateBy { it.id }
            dao.getAllInstallmentsOnce()
                .filter { it.obligationId in obsMap && it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L }
                .sortedWith(
                    compareByDescending<InstallmentEntity> {
                        it.statusEnum == InstallmentStatus.OVERDUE ||
                            JalaliCalendarEngine.diffJalaliDays(today, it.dueDateJalali) < 0
                    }.thenBy { it.dueDateJalali }
                )
                .map { inst ->
                    UnpaidDebtQuickItem(
                        installment = inst,
                        obligationTitle = obsMap[inst.obligationId]?.title ?: inst.title,
                        relativeDueLabelFa = JalaliCalendarEngine.formatRelativeDueStatusFa(today, inst.dueDateJalali)
                    )
                }
        }
        unpaidItems = loaded
        if (selectedInstallmentId == null && loaded.isNotEmpty()) {
            selectedInstallmentId = loaded.first().installment.id
            if (initialMode == WidgetQuickLogMode.DEBT_PAYMENT && amountInputText.isBlank()) {
                amountInputText = loaded.first().installment.remainingToman.toString()
            }
        }
    }

    val parsedAmountToman = remember(amountInputText) {
        val normalized = PersianCurrencyEngine.toEnglishDigits(amountInputText)
            .filter { it.isDigit() }
        normalized.toLongOrNull() ?: 0L
    }

    val animationController = LocalAnimationController.current
    val enterAnim = remember(animationController) {
        animationController.acquireFloatChannel(
            channelKey = AnimationController.CHANNEL_WIDGET_SHEET_ENTRANCE,
            initialValue = 0f
        )
    }
    LaunchedEffect(animationController) {
        animationController.animateModalEntrance(
            channelKey = AnimationController.CHANNEL_WIDGET_SHEET_ENTRANCE
        )
    }
    val modeChannel = animationController.rememberScreenNavigationTransition(
        targetState = mode,
        channelKey = AnimationController.CHANNEL_WIDGET_MODE_NAV,
        directionResolver = { prev, curr -> if (curr.ordinal >= prev.ordinal) -1 else 1 }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, tealAccent.copy(alpha = 0.45f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .controllerOverlayTransitionLayer(
                    progressAnim = enterAnim,
                    slideOffsetPx = 28f,
                    minScale = 0.94f
                )
                .clickable(enabled = false) {}
                .testTag("widget_quick_log_overlay_card")
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "widget_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(tealAccent.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = if (mode == WidgetQuickLogMode.EXPENSE) {
                                        Icons.AutoMirrored.Filled.ReceiptLong
                                    } else {
                                        Icons.Default.Bolt
                                    },
                                    contentDescription = null,
                                    tint = tealAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "ثبت سریع هزینه (پنجره شناور)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ثبت فوری در بودجه و دفتر کل بدون باز کردن برنامه اصلی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("widget_quick_log_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "بستن پنجره ثبت سریع",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "widget_mode_switcher") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WidgetQuickLogMode.entries.forEach { tab ->
                                val isSel = mode == tab
                                val bg = com.example.ui.components.rememberSpringColorAnimatable(
                                    targetColor = if (isSel) {
                                        if (tab == WidgetQuickLogMode.EXPENSE) goldAccent else tealAccent
                                    } else {
                                        Color.Transparent
                                    }
                                ).value
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            mode = tab
                                            errorMessage = null
                                            if (tab == WidgetQuickLogMode.DEBT_PAYMENT) {
                                                val cur = unpaidItems.firstOrNull { it.installment.id == selectedInstallmentId }
                                                    ?: unpaidItems.firstOrNull()
                                                if (cur != null) {
                                                    selectedInstallmentId = cur.installment.id
                                                    amountInputText = cur.installment.remainingToman.toString()
                                                }
                                            }
                                        }
                                        .testTag("widget_mode_${tab.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = tab.labelFa,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (isSel) Color(0xFF0A1619) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (mode == WidgetQuickLogMode.EXPENSE) {
                    item(key = "widget_expense_fields") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.controllerScreenTransitionLayer(
                                channel = modeChannel,
                                slideOffsetPx = 24f,
                                minAlpha = 0.2f,
                                minScale = 0.98f
                            )
                        ) {
                            // 1-Tap Quick Expense Presets (Fills Title, Default Amount & Budget Category)
                            Text(
                                text = "میانبرهای آماده ثبت سریع هزینه:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QuickLogWidgetEngine.QUICK_EXPENSE_PRESETS.forEach { preset ->
                                    val isSel = expenseTitle == preset.titleFa
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isSel) {
                                            goldAccent.copy(alpha = 0.22f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        },
                                        border = BorderStroke(
                                            0.8.dp,
                                            if (isSel) goldAccent else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                expenseTitle = preset.titleFa
                                                selectedBudgetCategory = preset.budgetCategory
                                                if (parsedAmountToman <= 0L) {
                                                    amountInputText = preset.defaultAmountToman.toString()
                                                }
                                                errorMessage = null
                                            }
                                            .testTag("widget_preset_${preset.id}")
                                    ) {
                                        Text(
                                            text = "${preset.shortBadgeFa} (${PersianCurrencyEngine.formatAmount(preset.defaultAmountToman)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (isSel) goldAccent else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }

                            // Expense Title Input
                            OutlinedTextField(
                                value = expenseTitle,
                                onValueChange = {
                                    expenseTitle = it
                                    selectedBudgetCategory = QuickLogWidgetEngine.inferBudgetCategoryIconKey(it)
                                    errorMessage = null
                                },
                                label = { Text("عنوان هزینه یا خرید") },
                                placeholder = { Text("مثلاً خرید سوپرمارکت یا قبض برق") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("widget_expense_title_input")
                            )

                            // Monthly Budget Category Selector Strip
                            Text(
                                text = "سرفصل بودجه ماهانه:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BudgetCategoryIconKey.entries.forEach { catKey ->
                                    val isCatSelected = selectedBudgetCategory == catKey
                                    val catColor = Color(catKey.colorHex)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isCatSelected) {
                                            catColor.copy(alpha = 0.22f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        },
                                        border = BorderStroke(
                                            width = if (isCatSelected) 1.2.dp else 0.75.dp,
                                            color = if (isCatSelected) catColor else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                selectedBudgetCategory = catKey
                                                if (expenseTitle.isBlank()) {
                                                    expenseTitle = catKey.defaultNameFa
                                                }
                                            }
                                            .testTag("widget_budget_cat_${catKey.name.lowercase()}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = budgetCategoryIconVector(catKey),
                                                contentDescription = null,
                                                tint = catColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = catKey.defaultNameFa,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isCatSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = if (isCatSelected) catColor else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            // Toggle: Paid immediately vs New unpaid debt
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (markExpenseAsPaid) {
                                            "پرداخت نقدی / کارتی (کسر از بودجه ماه جاری)"
                                        } else {
                                            "ثبت به‌عنوان بدهی پرداخت‌نشده"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (markExpenseAsPaid) {
                                            "هم‌زمان در دسته «${selectedBudgetCategory.defaultNameFa}» و گزارش هزینه‌ها ثبت می‌شود"
                                        } else {
                                            "به لیست اقساط در انتظار اضافه می‌شود"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = markExpenseAsPaid,
                                    onCheckedChange = { markExpenseAsPaid = it }
                                )
                            }
                        }
                    }
                } else {
                    if (unpaidItems.isEmpty()) {
                        item(key = "widget_no_unpaid") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = tealAccent.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .controllerScreenTransitionLayer(
                                        channel = modeChannel,
                                        slideOffsetPx = 24f,
                                        minAlpha = 0.2f,
                                        minScale = 0.98f
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = tealAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "هیچ قسط پرداخت‌نشده‌ای ندارید! همه بدهی‌ها تسویه شده‌اند.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "widget_unpaid_label") {
                            Text(
                                text = "انتخاب قسط بدهی برای ثبت پرداخت:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(
                            items = unpaidItems,
                            key = { "widget_unpaid_${it.installment.id}" }
                        ) { item ->
                            val isSelected = selectedInstallmentId == item.installment.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    tealAccent.copy(alpha = 0.15f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.2.dp else 0.8.dp,
                                    color = if (isSelected) tealAccent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = com.example.ui.components.TarazinoMotionSpecs.fluidBouncySpring(),
                                        placementSpec = com.example.ui.components.TarazinoMotionSpecs.fluidBouncyIntOffsetSpring(),
                                        fadeOutSpec = com.example.ui.components.TarazinoMotionSpecs.fluidBouncySpring()
                                    )
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedInstallmentId = item.installment.id
                                        amountInputText = item.installment.remainingToman.toString()
                                        errorMessage = null
                                    }
                                    .testTag("widget_debt_item_${item.installment.id}")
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
                                            text = item.obligationTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.installment.title} • ${item.relativeDueLabelFa}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = PersianCurrencyEngine.formatAmount(item.installment.remainingToman),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) tealAccent else goldAccent
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "widget_amount_and_submit") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = amountInputText,
                            onValueChange = { raw ->
                                amountInputText = PersianCurrencyEngine.toEnglishDigits(raw).filter { it.isDigit() }
                                errorMessage = null
                            },
                            label = {
                                Text(
                                    if (mode == WidgetQuickLogMode.EXPENSE) "مبلغ هزینه (تومان)"
                                    else "مبلغ پرداختی (تومان — کامل یا جزئی)"
                                )
                            },
                            supportingText = {
                                if (parsedAmountToman > 0L) {
                                    Text(
                                        text = PersianCurrencyEngine.formatAmount(parsedAmountToman),
                                        color = tealAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("widget_amount_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QUICK_AMOUNT_PRESETS_TOMAN.forEach { (delta, labelFa) ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            val nextVal = parsedAmountToman + delta
                                            amountInputText = nextVal.toString()
                                            errorMessage = null
                                        }
                                ) {
                                    Text(
                                        text = labelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("یادداشت کوتاه (اختیاری)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.danger,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = {
                                val effectiveTitle = if (mode == WidgetQuickLogMode.EXPENSE && expenseTitle.isBlank()) {
                                    selectedBudgetCategory.defaultNameFa
                                } else {
                                    expenseTitle
                                }
                                val validation = QuickLogWidgetEngine.validateInput(
                                    mode = mode,
                                    title = effectiveTitle,
                                    amountToman = parsedAmountToman,
                                    selectedInstallmentId = selectedInstallmentId
                                )
                                if (validation is QuickLogValidationResult.Invalid) {
                                    errorMessage = validation.errorMessageFa
                                    return@Button
                                }

                                isSaving = true
                                scope.launch {
                                    val today = JalaliCalendarEngine.todayJalali()
                                    val successMsg = withContext(Dispatchers.IO) {
                                        if (mode == WidgetQuickLogMode.EXPENSE) {
                                            repository.recordQuickExpenseFromHomeScreen(
                                                title = effectiveTitle,
                                                amountToman = parsedAmountToman,
                                                budgetCategoryIconKey = selectedBudgetCategory,
                                                markAsPaidImmediately = markExpenseAsPaid,
                                                note = noteText,
                                                dateJalali = today
                                            )
                                        } else {
                                            val target = unpaidItems.firstOrNull {
                                                it.installment.id == selectedInstallmentId
                                            } ?: return@withContext "قسط انتخاب‌شده یافت نشد."
                                            val updated = QuickLogWidgetEngine.applyQuickDebtPayment(
                                                installment = target.installment,
                                                paymentAmountToman = parsedAmountToman,
                                                todayJalali = today
                                            )
                                            repository.updateInstallment(updated)
                                            if (updated.statusEnum == InstallmentStatus.PAID) {
                                                "قسط «${target.obligationTitle}» به‌طور کامل تسویه شد."
                                            } else {
                                                "پرداخت جزئی ${PersianCurrencyEngine.formatAmount(parsedAmountToman)} برای «${target.obligationTitle}» ثبت شد."
                                            }
                                        }
                                    }
                                    isSaving = false
                                    onCompleted(successMsg)
                                }
                            },
                            enabled = !isSaving && (mode == WidgetQuickLogMode.EXPENSE || unpaidItems.isNotEmpty()),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (mode == WidgetQuickLogMode.EXPENSE) goldAccent else tealAccent,
                                contentColor = Color(0xFF061619)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("widget_quick_log_submit_btn")
                        ) {
                            Text(
                                text = if (isSaving) {
                                    "در حال ثبت..."
                                } else if (mode == WidgetQuickLogMode.EXPENSE) {
                                    "ثبت فوری هزینه در «${selectedBudgetCategory.defaultNameFa}»"
                                } else {
                                    "ثبت پرداخت بدهی"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}
