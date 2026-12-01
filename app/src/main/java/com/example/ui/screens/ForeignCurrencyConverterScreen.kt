package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryIconKey
import com.example.domain.ForeignCurrencyTransactionEngine
import com.example.domain.ForeignDebtCurrency
import com.example.domain.ForeignTransactionKind
import com.example.domain.OfflineCurrencyDebtConverterEngine
import com.example.domain.RecordedForeignTransactionRecord
import com.example.ui.components.FormattedMoneyText
import com.example.ui.components.TarazinoAutoSizeText
import com.example.ui.components.TarazinoGlassCard
import com.example.ui.components.TarazinoSectionHeader
import com.example.ui.components.TarazinoStatusPill
import com.example.ui.components.budgetCategoryIconVector
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Full-screen **Foreign Currency Converter & Multi-Currency Transaction Recorder**.
 *
 * Allows users to:
 * 1. Set and save custom manual exchange rates (offline-first) for USD, EUR, AED, GBP, CAD, TRY, USDT, and 18k Gold.
 * 2. Enter expenses, debts, or receivables in any foreign currency with instant automatic conversion to local Toman/Rial.
 * 3. Persist converted local transactions directly into Room (monthly budget categories + ledger) while preserving
 *    the exact original foreign amount and locked manual rate for audit & FX revaluation tracking.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForeignCurrencyConverterScreen(
    manualRates: Map<ForeignDebtCurrency, Long>,
    recordedTransactions: List<RecordedForeignTransactionRecord>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    onUpdateManualRate: (ForeignDebtCurrency, Long) -> Unit,
    onResetManualRate: (ForeignDebtCurrency) -> Unit,
    onRecordForeignTransaction: (
        title: String,
        currency: ForeignDebtCurrency,
        foreignAmount: Double,
        manualRateToman: Long,
        kind: ForeignTransactionKind,
        budgetCategoryIconKey: BudgetCategoryIconKey,
        dateJalali: String,
        note: String
    ) -> Unit,
    onDeleteRecordedTransaction: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val ext = LocalTarazinoColors.current
    val tealAccent = ext.positive
    val goldAccent = MaterialTheme.colorScheme.secondary

    var selectedCurrency by remember { mutableStateOf(ForeignDebtCurrency.USD) }
    val savedRateForSelected = manualRates[selectedCurrency] ?: selectedCurrency.defaultManualRateToman
    var manualRateInput by remember(selectedCurrency, savedRateForSelected) {
        mutableStateOf(savedRateForSelected.toString())
    }
    val effectiveRateToman = manualRateInput.toLongOrNull()?.coerceAtLeast(1L) ?: savedRateForSelected

    var selectedKind by remember { mutableStateOf(ForeignTransactionKind.EXPENSE) }
    var selectedBudgetCategory by remember { mutableStateOf(BudgetCategoryIconKey.SHOPPING) }
    var isForeignToLocalMode by remember { mutableStateOf(true) }
    var foreignAmountInput by remember(selectedCurrency) {
        mutableStateOf(if (selectedCurrency == ForeignDebtCurrency.GOLD_GRAM) "1.5" else "100")
    }
    var localTomanInput by remember(selectedCurrency) {
        mutableStateOf("7200000")
    }
    var txTitleInput by remember { mutableStateOf("") }
    var txDateJalali by remember { mutableStateOf(JalaliCalendarEngine.todayJalali()) }
    var txNoteInput by remember { mutableStateOf("") }
    var filterCurrency by remember { mutableStateOf<ForeignDebtCurrency?>(null) }

    val effectiveForeignAmount = if (isForeignToLocalMode) {
        foreignAmountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    } else {
        val localToman = localTomanInput.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        OfflineCurrencyDebtConverterEngine.convertTomanToForeign(localToman, effectiveRateToman)
    }

    val liveRatesMap = remember(manualRates, selectedCurrency, effectiveRateToman) {
        manualRates.toMutableMap().apply { put(selectedCurrency, effectiveRateToman) }
    }

    val liveConversion = remember(
        txTitleInput,
        selectedCurrency,
        effectiveForeignAmount,
        effectiveRateToman,
        selectedKind,
        txNoteInput,
        currencyUnit
    ) {
        ForeignCurrencyTransactionEngine.convertTransaction(
            title = txTitleInput,
            currency = selectedCurrency,
            foreignAmount = effectiveForeignAmount,
            manualRateToman = effectiveRateToman,
            kind = selectedKind,
            note = txNoteInput,
            displayUnit = currencyUnit
        )
    }

    val summary = remember(recordedTransactions, liveRatesMap) {
        ForeignCurrencyTransactionEngine.summarizeTransactions(
            records = recordedTransactions,
            currentManualRates = liveRatesMap
        )
    }

    val visibleRecords = remember(summary.records, filterCurrency) {
        val target = filterCurrency
        if (target == null) summary.records else summary.records.filter { it.currency == target }
    }

    val quickForeignPresets = remember(selectedCurrency) {
        if (selectedCurrency == ForeignDebtCurrency.GOLD_GRAM) {
            listOf("۰٫۵" to "0.5", "۱" to "1", "۲٫۵" to "2.5", "۵" to "5")
        } else {
            listOf("۱۰" to "10", "۵۰" to "50", "۱۰۰" to "100", "۲۵۰" to "250", "۵۰۰" to "500")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "مبدل ارز و ثبت تراکنش ارزی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "تبدیل خودکار به پول محلی با نرخ دستی دلخواه شما",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("fx_screen_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("foreign_currency_converter_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Currency Selector & Manual Exchange Rate Configuration Card
            item(key = "fx_rate_config_card") {
                TarazinoGlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarazinoSectionHeader(
                            title = "انتخاب ارز و تنظیم نرخ تبدیل دستی",
                            subtitle = "نرخ هر ارز به‌صورت آفلاین ذخیره و در تبدیل تراکنش‌ها اعمال می‌شود",
                            icon = Icons.Default.Tune,
                            accentColor = tealAccent
                        )

                        // Currency Chips Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ForeignDebtCurrency.entries.forEach { curr ->
                                val isSelected = curr == selectedCurrency
                                val accent = Color(curr.accentColorHex)
                                val rateVal = liveRatesMap[curr] ?: curr.defaultManualRateToman
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) accent.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 0.8.dp,
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            selectedCurrency = curr
                                            val nextRate = manualRates[curr] ?: curr.defaultManualRateToman
                                            manualRateInput = nextRate.toString()
                                        }
                                        .testTag("fx_screen_currency_${curr.code}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = curr.shortLabelFa,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = PersianCurrencyEngine.isolateLtr(curr.symbol),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = PersianCurrencyEngine.formatAmount(
                                                amountToman = rateVal,
                                                unit = currencyUnit,
                                                includeUnit = true,
                                                privacyMasked = privacyMasked
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        // Manual Rate Input Field
                        OutlinedTextField(
                            value = PersianCurrencyEngine.toPersianDigits(manualRateInput),
                            onValueChange = { raw ->
                                val clean = PersianCurrencyEngine.toEnglishDigits(raw)
                                    .filter { it.isDigit() }
                                    .take(11)
                                manualRateInput = clean
                                val parsed = clean.toLongOrNull()
                                if (parsed != null && parsed > 0L) {
                                    onUpdateManualRate(selectedCurrency, parsed)
                                }
                            },
                            label = {
                                Text("نرخ دستی هر ۱ ${selectedCurrency.shortLabelFa} به تومان")
                            },
                            supportingText = {
                                Text(
                                    text = ForeignCurrencyTransactionEngine.formatInverseLocalToForeignHint(
                                        localSampleToman = 1_000_000L,
                                        currency = selectedCurrency,
                                        manualRateToman = effectiveRateToman,
                                        displayUnit = currencyUnit
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tealAccent
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fx_screen_manual_rate_input")
                        )

                        // Quick Rate Sensitivity Steppers + Reset to Default
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                -0.05 to "−۵٪",
                                -0.01 to "−۱٪",
                                0.01 to "+۱٪",
                                0.05 to "+۵٪"
                            ).forEach { (delta, label) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val updated = (effectiveRateToman.toDouble() * (1.0 + delta))
                                                .roundToLong()
                                                .coerceAtLeast(1L)
                                            manualRateInput = updated.toString()
                                            onUpdateManualRate(selectedCurrency, updated)
                                        }
                                ) {
                                    Text(
                                        text = PersianCurrencyEngine.isolateLtr(label),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = goldAccent.copy(alpha = 0.16f),
                                border = BorderStroke(0.75.dp, goldAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        manualRateInput = selectedCurrency.defaultManualRateToman.toString()
                                        onResetManualRate(selectedCurrency)
                                    }
                                    .testTag("fx_screen_reset_rate_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = null,
                                        tint = goldAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "نرخ پایه",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = goldAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Record Foreign Currency Transaction Form with Live Auto-Conversion
            item(key = "fx_record_transaction_card") {
                TarazinoGlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarazinoSectionHeader(
                            title = "ثبت تراکنش با ارز خارجی",
                            subtitle = selectedKind.descriptionFa,
                            icon = Icons.Default.CurrencyExchange,
                            accentColor = goldAccent
                        )

                        // Transaction Kind Selector (Expense / Debt / Income)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ForeignTransactionKind.entries.forEach { kind ->
                                val isSelected = selectedKind == kind
                                val kindAccent = Color(kind.accentColorHex)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedKind = kind },
                                    label = {
                                        TarazinoAutoSizeText(
                                            text = kind.shortLabelFa,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                            maxLines = 1,
                                            minFontSize = 9.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = kindAccent.copy(alpha = 0.20f),
                                        selectedLabelColor = kindAccent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("fx_tx_kind_${kind.name.lowercase()}")
                                )
                            }
                        }

                        // Direction Header + Bidirectional Swap Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isForeignToLocalMode) {
                                    "ورود مبلغ به ${selectedCurrency.shortLabelFa} ← تبدیل به پول محلی"
                                } else {
                                    "ورود مبلغ تومانی ← محاسبه معادل ${selectedCurrency.shortLabelFa}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tealAccent.copy(alpha = 0.14f),
                                border = BorderStroke(0.75.dp, tealAccent.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (isForeignToLocalMode) {
                                            localTomanInput = liveConversion.convertedAmountToman.toString()
                                        } else {
                                            val formatted = "%.2f".format(Locale.US, effectiveForeignAmount)
                                                .trimEnd('0')
                                                .trimEnd('.')
                                            foreignAmountInput = formatted.ifBlank { "0" }
                                        }
                                        isForeignToLocalMode = !isForeignToLocalMode
                                    }
                                    .testTag("fx_screen_swap_direction_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapVert,
                                        contentDescription = "تبدیل معکوس",
                                        tint = tealAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "معکوس",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tealAccent
                                    )
                                }
                            }
                        }

                        // Amount Field
                        if (isForeignToLocalMode) {
                            OutlinedTextField(
                                value = PersianCurrencyEngine.toPersianDigits(foreignAmountInput),
                                onValueChange = { raw ->
                                    val clean = PersianCurrencyEngine.toEnglishDigits(raw)
                                        .replace('٫', '.')
                                        .filter { it.isDigit() || it == '.' }
                                    if (clean.count { it == '.' } <= 1 && clean.length <= 12) {
                                        foreignAmountInput = clean
                                    }
                                },
                                label = { Text("مبلغ تراکنش به ${selectedCurrency.labelFa}") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("fx_screen_foreign_amount_input")
                            )

                            // Quick Foreign Amount Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickForeignPresets.forEach { (labelFa, rawVal) ->
                                    FilterChip(
                                        selected = foreignAmountInput == rawVal,
                                        onClick = { foreignAmountInput = rawVal },
                                        label = {
                                            Text(
                                                text = "$labelFa ${selectedCurrency.shortLabelFa}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = PersianCurrencyEngine.toPersianDigits(localTomanInput),
                                onValueChange = { raw ->
                                    localTomanInput = PersianCurrencyEngine.toEnglishDigits(raw)
                                        .filter { it.isDigit() }
                                        .take(13)
                                },
                                label = { Text("مبلغ تراکنش به تومان") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("fx_screen_local_amount_input")
                            )
                        }

                        // Live Automatic Local Currency Conversion Readout Banner
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, tealAccent.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            tealAccent.copy(alpha = 0.14f),
                                            goldAccent.copy(alpha = 0.10f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .testTag("fx_screen_live_conversion_banner")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "معادل خودکار پول محلی:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TarazinoStatusPill(
                                        text = "${liveConversion.formattedForeignAmountFa} × ${liveConversion.formattedManualRateFa}",
                                        accentColor = goldAccent
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FormattedMoneyText(
                                        amountToman = liveConversion.convertedAmountToman,
                                        unit = currencyUnit,
                                        privacyMasked = privacyMasked,
                                        style = MaterialTheme.typography.titleLarge,
                                        numberColor = tealAccent,
                                        minFontSize = 13.sp
                                    )
                                    Text(
                                        text = PersianCurrencyEngine.formatAmount(
                                            amountToman = liveConversion.convertedAmountToman,
                                            unit = if (currencyUnit == CurrencyUnit.TOMAN) CurrencyUnit.RIAL else CurrencyUnit.TOMAN,
                                            includeUnit = true,
                                            privacyMasked = privacyMasked
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (!privacyMasked && liveConversion.convertedAmountToman > 0L) {
                                    Text(
                                        text = PersianCurrencyEngine.amountToPersianWords(
                                            liveConversion.convertedAmountToman,
                                            currencyUnit
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Transaction Title Input
                        OutlinedTextField(
                            value = txTitleInput,
                            onValueChange = { txTitleInput = it },
                            label = { Text("عنوان تراکنش (مثلاً رزرو هتل، خرید اشتراک، خرید تجهیزات)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fx_screen_tx_title_input")
                        )

                        // Budget Category Picker (for Expenses so it updates Monthly Spending Pie Chart & Alerts)
                        if (selectedKind == ForeignTransactionKind.EXPENSE) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "دسته‌بندی بودجه ماهانه (کسر خودکار از بودجه محلی):",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BudgetCategoryIconKey.entries.forEach { catKey ->
                                        val isSelected = selectedBudgetCategory == catKey
                                        val catColor = Color(catKey.colorHex)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { selectedBudgetCategory = catKey },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = budgetCategoryIconVector(catKey),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = catKey.defaultNameFa,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = catColor.copy(alpha = 0.20f),
                                                selectedLabelColor = catColor,
                                                selectedLeadingIconColor = catColor
                                            ),
                                            modifier = Modifier.testTag("fx_screen_cat_${catKey.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        // Jalali Date & Optional Note Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = txDateJalali,
                                onValueChange = { txDateJalali = it },
                                label = { Text("تاریخ (شمسی)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.44f)
                                    .testTag("fx_screen_tx_date_input")
                            )
                            OutlinedTextField(
                                value = txNoteInput,
                                onValueChange = { txNoteInput = it },
                                label = { Text("توضیح اختیاری") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.56f)
                                    .testTag("fx_screen_tx_note_input")
                            )
                        }

                        // Submit Record Button
                        Button(
                            onClick = {
                                if (effectiveForeignAmount > 0.0 && liveConversion.convertedAmountToman > 0L) {
                                    onRecordForeignTransaction(
                                        txTitleInput.trim(),
                                        selectedCurrency,
                                        effectiveForeignAmount,
                                        effectiveRateToman,
                                        selectedKind,
                                        selectedBudgetCategory,
                                        JalaliCalendarEngine.normalizeJalaliDate(txDateJalali),
                                        txNoteInput.trim()
                                    )
                                    txTitleInput = ""
                                    txNoteInput = ""
                                }
                            },
                            enabled = effectiveForeignAmount > 0.0 && liveConversion.convertedAmountToman > 0L,
                            shape = RoundedCornerShape(15.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tealAccent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("fx_screen_record_tx_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCard,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ثبت ${selectedKind.shortLabelFa} با تبدیل خودکار به پول محلی",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // 3. Recorded Foreign Currency Transactions History & Revaluation Card
            item(key = "fx_history_header_card") {
                TarazinoGlassCard(cornerRadius = 22.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TarazinoSectionHeader(
                            title = "دفترچه تراکنش‌های ارزی ثبت‌شده",
                            subtitle = "نگهداری دقیق مبلغ ارزی، نرخ دستی زمان ثبت و معادل محلی",
                            icon = Icons.Default.ReceiptLong,
                            accentColor = MaterialTheme.colorScheme.primary,
                            trailing = {
                                TarazinoStatusPill(
                                    text = "${PersianCurrencyEngine.toPersianDigits(summary.totalCount.toString())} تراکنش",
                                    accentColor = tealAccent
                                )
                            }
                        )

                        // Summary KPIs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "جمع هزینه‌های ارزی",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    FormattedMoneyText(
                                        amountToman = summary.totalExpensesToman,
                                        unit = currencyUnit,
                                        privacyMasked = privacyMasked,
                                        style = MaterialTheme.typography.titleSmall,
                                        numberColor = ext.danger
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.weight(1f)
                            ) {
                                val delta = summary.totalFxDeltaToman
                                val deltaColor = when {
                                    delta > 0L -> ext.warning
                                    delta < 0L -> tealAccent
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = if (delta >= 0L) "اثر نوسان نرخ فعلی" else "کاهش معادل فعلی",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    FormattedMoneyText(
                                        amountToman = abs(delta),
                                        unit = currencyUnit,
                                        privacyMasked = privacyMasked,
                                        style = MaterialTheme.typography.titleSmall,
                                        numberColor = deltaColor
                                    )
                                }
                            }
                        }

                        // Filter Chips by Currency
                        if (summary.breakdownByCurrency.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = filterCurrency == null,
                                    onClick = { filterCurrency = null },
                                    label = { Text("همه ارزها", style = MaterialTheme.typography.labelSmall) }
                                )
                                summary.breakdownByCurrency.forEach { brk ->
                                    val selected = filterCurrency == brk.currency
                                    FilterChip(
                                        selected = selected,
                                        onClick = { filterCurrency = if (selected) null else brk.currency },
                                        label = {
                                            Text(
                                                text = "${brk.currency.shortLabelFa} (${PersianCurrencyEngine.toPersianDigits(brk.transactionCount.toString())})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (visibleRecords.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = tealAccent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Text(
                                        text = "هنوز تراکنش ارزی ثبت نشده است",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "از فرم بالا مبلغ ارزی را وارد کرده و با یک لمس به صورت خودکار با نرخ دستی به پول محلی ثبت کنید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Individual Recorded Foreign Transaction Cards
            items(
                items = visibleRecords,
                key = { "recorded_fx_tx_${it.id}" }
            ) { rec ->
                val currColor = Color(rec.currency.accentColorHex)
                val kindColor = Color(rec.kind.accentColorHex)
                val revaluedToman = ForeignCurrencyTransactionEngine.calculateRevaluedLocalToman(
                    record = rec,
                    currentManualRates = liveRatesMap
                )
                val deltaToman = revaluedToman - rec.convertedAmountToman

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, currColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fx_screen_tx_row_${rec.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(currColor.copy(alpha = 0.18f))
                            ) {
                                Text(
                                    text = rec.currency.symbol,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Black,
                                    color = currColor
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = rec.titleFa,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    TarazinoStatusPill(
                                        text = rec.kind.shortLabelFa,
                                        accentColor = kindColor
                                    )
                                }
                                Text(
                                    text = buildString {
                                        append(PersianCurrencyEngine.toPersianDigits(rec.dateJalali))
                                        if (rec.kind == ForeignTransactionKind.EXPENSE) {
                                            append(" • ")
                                            append(rec.budgetCategoryIconKey.defaultNameFa)
                                        }
                                        append(" • نرخ ثبت: ")
                                        append(
                                            PersianCurrencyEngine.formatAmount(
                                                amountToman = rec.manualRateToman,
                                                unit = currencyUnit,
                                                includeUnit = true,
                                                privacyMasked = privacyMasked
                                            )
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { onDeleteRecordedTransaction(rec.id) },
                                modifier = Modifier.testTag("fx_screen_delete_tx_${rec.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "حذف تراکنش ارزی",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "مبلغ اصلی ارزی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = OfflineCurrencyDebtConverterEngine.formatForeignAmount(
                                        amount = rec.foreignAmount,
                                        currency = rec.currency
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Black,
                                    color = currColor
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "معادل ثبت‌شده در پول محلی",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FormattedMoneyText(
                                    amountToman = rec.convertedAmountToman,
                                    unit = currencyUnit,
                                    privacyMasked = privacyMasked,
                                    style = MaterialTheme.typography.labelLarge,
                                    numberColor = tealAccent
                                )
                            }
                        }

                        if (deltaToman != 0L) {
                            Text(
                                text = "ارزش مجدد با نرخ دستی امروز: ${
                                    PersianCurrencyEngine.formatAmount(
                                        amountToman = revaluedToman,
                                        unit = currencyUnit,
                                        includeUnit = true,
                                        privacyMasked = privacyMasked
                                    )
                                } (${if (deltaToman > 0L) "+" else "−"}${
                                    PersianCurrencyEngine.formatAmount(
                                        amountToman = abs(deltaToman),
                                        unit = currencyUnit,
                                        includeUnit = true,
                                        privacyMasked = privacyMasked
                                    )
                                })",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (deltaToman > 0L) ext.warning else tealAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (rec.note.isNotBlank()) {
                            Text(
                                text = "یادداشت: ${rec.note}",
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
