package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import com.example.domain.CustomOfflineCurrency
import com.example.domain.ForeignDebtCurrency
import com.example.domain.OfflineCurrencyOption
import com.example.domain.OfflineMultiCurrencyDebtItem
import com.example.domain.SimpleOfflineCurrencyConverterEngine
import com.example.ui.theme.LocalTarazinoColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private const val SIMPLE_FX_PREFS = "tarazino_simple_offline_fx_v1"
private const val KEY_CUSTOM_CURRENCIES = "custom_offline_currencies_v1"
private const val KEY_MULTI_CURRENCY_DEBTS = "simple_multi_currency_debts_v1"

/**
 * Simple, fast **Offline Currency Converter & Custom Exchange Rate Manager** for
 * converting any pair of currencies (including Toman, built-in currencies, and user-defined
 * custom currencies) and valuing multi-currency debts with custom offline rates.
 */
@Composable
fun SimpleOfflineCurrencyConverterCard(
    manualRates: Map<ForeignDebtCurrency, Long>,
    currencyUnit: CurrencyUnit,
    privacyMasked: Boolean,
    domesticRemainingDebtToman: Long = 0L,
    onUpdateBuiltInRate: (ForeignDebtCurrency, Long) -> Unit,
    onResetBuiltInRate: (ForeignDebtCurrency) -> Unit,
    onShowToast: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalTarazinoColors.current
    val prefs = remember(context) {
        context.getSharedPreferences(SIMPLE_FX_PREFS, Context.MODE_PRIVATE)
    }

    var customCurrencies by remember {
        mutableStateOf(
            SimpleOfflineCurrencyConverterEngine.deserializeCustomCurrencies(
                prefs.getString(KEY_CUSTOM_CURRENCIES, null)
            )
        )
    }
    var trackedDebts by remember {
        mutableStateOf(
            SimpleOfflineCurrencyConverterEngine.deserializeDebts(
                prefs.getString(KEY_MULTI_CURRENCY_DEBTS, null)
            )
        )
    }

    fun persistCustomCurrencies(updated: List<CustomOfflineCurrency>) {
        customCurrencies = updated
        prefs.edit()
            .putString(KEY_CUSTOM_CURRENCIES, SimpleOfflineCurrencyConverterEngine.serializeCustomCurrencies(updated))
            .apply()
    }

    fun persistTrackedDebts(updated: List<OfflineMultiCurrencyDebtItem>) {
        trackedDebts = updated
        prefs.edit()
            .putString(KEY_MULTI_CURRENCY_DEBTS, SimpleOfflineCurrencyConverterEngine.serializeDebts(updated))
            .apply()
    }

    val catalog = remember(manualRates, customCurrencies) {
        SimpleOfflineCurrencyConverterEngine.buildCurrencyCatalog(
            manualRates = manualRates,
            customCurrencies = customCurrencies
        )
    }

    var fromCode by remember { mutableStateOf(ForeignDebtCurrency.USD.code) }
    var toCode by remember { mutableStateOf(SimpleOfflineCurrencyConverterEngine.CODE_TOMAN) }
    var amountText by remember { mutableStateOf("100") }

    // Active non-Toman currency whose custom exchange rate can be edited inline
    val editableCurrency: OfflineCurrencyOption = remember(fromCode, toCode, catalog) {
        val fromOpt = catalog.firstOrNull { it.code == fromCode }
        val toOpt = catalog.firstOrNull { it.code == toCode }
        when {
            fromOpt != null && !fromOpt.isBaseToman -> fromOpt
            toOpt != null && !toOpt.isBaseToman -> toOpt
            else -> catalog.firstOrNull { !it.isBaseToman } ?: catalog.first()
        }
    }

    var rateInputText by remember(editableCurrency.code, editableCurrency.rateToToman) {
        mutableStateOf(editableCurrency.rateToToman.roundToLong().toString())
    }

    // Apply live unsaved typed rate immediately for smooth instant preview
    val liveCatalog = remember(catalog, editableCurrency.code, rateInputText) {
        val typed = parsePositiveDouble(rateInputText)
        if (typed != null && typed > 0.0) {
            catalog.map { opt ->
                if (opt.code == editableCurrency.code) opt.copy(rateToToman = typed) else opt
            }
        } else {
            catalog
        }
    }

    val parsedAmount = parsePositiveDouble(amountText) ?: 0.0
    val quote = remember(parsedAmount, fromCode, toCode, liveCatalog, currencyUnit) {
        SimpleOfflineCurrencyConverterEngine.convert(
            amount = parsedAmount,
            fromCode = fromCode,
            toCode = toCode,
            catalog = liveCatalog,
            displayUnit = currencyUnit
        )
    }

    val debtSummary = remember(trackedDebts, liveCatalog, domesticRemainingDebtToman) {
        SimpleOfflineCurrencyConverterEngine.evaluateMultiCurrencyDebts(
            debts = trackedDebts,
            catalog = liveCatalog,
            domesticRemainingDebtToman = domesticRemainingDebtToman
        )
    }

    var showAddCustomCurrencyDialog by remember { mutableStateOf(false) }
    var showAddDebtDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("simple_offline_currency_converter_card"),
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainerLow,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ext.info.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CurrencyExchange,
                            contentDescription = "مبدل آفلاین ارز",
                            tint = ext.info,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "مبدل ساده آفلاین ارز و بدهی چندارزی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WifiOff,
                                contentDescription = null,
                                tint = ext.positive,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "۱۰۰٪ آفلاین با نرخ‌های سفارشی شما",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showAddCustomCurrencyDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("simple_fx_add_custom_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("ارز جدید", style = MaterialTheme.typography.labelSmall)
                }
            }

            // From Currency Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "از ارز مبدا:",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    catalog.forEach { option ->
                        FilterChip(
                            selected = fromCode == option.code,
                            onClick = { fromCode = option.code },
                            label = {
                                Text(
                                    text = "${option.labelFa} (${option.code})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cs.primary.copy(alpha = 0.16f),
                                selectedLabelColor = cs.primary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("simple_fx_from_${option.code}")
                        )
                    }
                }
            }

            // Amount Input + Swap Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        amountText = cleanDecimalInput(raw)
                    },
                    label = { Text("مبلغ (${quote.fromCurrency.labelFa})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("simple_fx_amount_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.primaryContainer.copy(alpha = 0.65f)
                ) {
                    IconButton(
                        onClick = {
                            val oldFrom = fromCode
                            fromCode = toCode
                            toCode = oldFrom
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("simple_fx_swap_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = "جابجایی ارز مبدا و مقصد",
                            tint = cs.primary
                        )
                    }
                }
            }

            // To Currency Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "به ارز مقصد:",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    catalog.forEach { option ->
                        FilterChip(
                            selected = toCode == option.code,
                            onClick = { toCode = option.code },
                            label = {
                                Text(
                                    text = "${option.labelFa} (${option.code})",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.positive.copy(alpha = 0.18f),
                                selectedLabelColor = ext.positive
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("simple_fx_to_${option.code}")
                        )
                    }
                }
            }

            // Live Converted Output Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerHigh,
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("simple_fx_result_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "معادل تبدیل‌شده (${quote.toCurrency.labelFa})",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = if (privacyMasked) "••••••" else quote.formattedResultFa,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = cs.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("simple_fx_result_value")
                    )
                    Text(
                        text = "نرخ تبدیل: ${quote.formattedUnitRateFa}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            // Inline Custom Exchange Rate Editor
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "نرخ سفارشی ۱ ${editableCurrency.labelFa} (${editableCurrency.code}) به تومان:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (editableCurrency.isCustom) {
                            IconButton(
                                onClick = {
                                    val filtered = customCurrencies.filterNot {
                                        it.code.equals(editableCurrency.code, ignoreCase = true)
                                    }
                                    persistCustomCurrencies(filtered)
                                    if (fromCode == editableCurrency.code) fromCode = ForeignDebtCurrency.USD.code
                                    if (toCode == editableCurrency.code) toCode = SimpleOfflineCurrencyConverterEngine.CODE_TOMAN
                                    onShowToast("ارز سفارشی ${editableCurrency.code} حذف شد.")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "حذف ارز سفارشی",
                                    tint = ext.danger
                                )
                            }
                        } else if (editableCurrency.builtInCurrency != null) {
                            IconButton(
                                onClick = {
                                    onResetBuiltInRate(editableCurrency.builtInCurrency)
                                    onShowToast("نرخ ${editableCurrency.labelFa} به پیش‌فرض بازنشانی شد.")
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Restore,
                                    contentDescription = "بازنشانی نرخ پیش‌فرض",
                                    tint = cs.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = rateInputText,
                            onValueChange = { raw -> rateInputText = cleanDecimalInput(raw) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            suffix = { Text("تومان") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("simple_fx_rate_input")
                        )
                        Button(
                            onClick = {
                                val parsed = parsePositiveDouble(rateInputText)
                                if (parsed != null && parsed > 0.0) {
                                    val builtIn = editableCurrency.builtInCurrency
                                    if (builtIn != null) {
                                        onUpdateBuiltInRate(builtIn, parsed.roundToLong().coerceAtLeast(1L))
                                    } else if (editableCurrency.isCustom) {
                                        val updated = customCurrencies.map { c ->
                                            if (c.code.equals(editableCurrency.code, ignoreCase = true)) {
                                                c.copy(rateToToman = parsed)
                                            } else c
                                        }
                                        persistCustomCurrencies(updated)
                                    }
                                    onShowToast("نرخ سفارشی ${editableCurrency.labelFa} ذخیره شد.")
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("simple_fx_save_rate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("ذخیره نرخ", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))

            // Multi-Currency Debts Quick Tracker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "بدهی‌های چندارزی (${PersianCurrencyEngine.toPersianDigits(debtSummary.evaluatedDebts.size.toString())})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Text(
                        text = "معادل کل ارزی: ${PersianCurrencyEngine.formatCompactAmount(debtSummary.totalForeignDebtToman, currencyUnit, privacyMasked)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.warning,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = { showAddDebtDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("simple_fx_add_debt_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("ثبت بدهی ارزی", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (debtSummary.evaluatedDebts.isEmpty()) {
                Text(
                    text = "بدهی‌های دلاری، یورویی یا ارزهای سفارشی خود را ثبت کنید تا با تغییر هر نرخ، معادل ریالی و اختلاف ارزی آن‌ها آنی محاسبه شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    debtSummary.evaluatedDebts.forEach { eval ->
                        val varianceColor = when {
                            eval.fxVarianceToman > 0L -> ext.danger
                            eval.fxVarianceToman < 0L -> ext.positive
                            else -> cs.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.surface,
                            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = eval.debt.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${SimpleOfflineCurrencyConverterEngine.formatNumberFa(eval.debt.foreignAmount, eval.currencyOption.decimalPlaces)} ${eval.currencyOption.code} • نرخ فعلی ${PersianCurrencyEngine.formatNumberWithCommas(eval.currentRateToToman.roundToLong())} ت",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                    if (eval.fxVarianceToman != 0L) {
                                        val sign = if (eval.fxVarianceToman > 0L) "+" else "-"
                                        Text(
                                            text = "تفاوت نوسان نرخ: $sign${PersianCurrencyEngine.formatCompactAmount(abs(eval.fxVarianceToman), currencyUnit, privacyMasked)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = varianceColor
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = PersianCurrencyEngine.formatCompactAmount(
                                            eval.currentEquivalentToman,
                                            currencyUnit,
                                            privacyMasked
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = cs.primary
                                    )
                                    IconButton(
                                        onClick = {
                                            persistTrackedDebts(trackedDebts.filterNot { it.id == eval.debt.id })
                                            onShowToast("بدهی ارزی حذف شد.")
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "حذف بدهی ارزی",
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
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

    if (showAddCustomCurrencyDialog) {
        AddCustomOfflineCurrencyDialog(
            onDismiss = { showAddCustomCurrencyDialog = false },
            onConfirm = { newCustom ->
                val withoutDup = customCurrencies.filterNot { it.code.equals(newCustom.code, ignoreCase = true) }
                persistCustomCurrencies(withoutDup + newCustom)
                fromCode = newCustom.code
                showAddCustomCurrencyDialog = false
                onShowToast("ارز سفارشی ${newCustom.nameFa} (${newCustom.code}) ثبت شد.")
            }
        )
    }

    if (showAddDebtDialog) {
        AddMultiCurrencyDebtDialog(
            currencies = catalog.filter { !it.isBaseToman },
            defaultCurrencyCode = editableCurrency.code,
            onDismiss = { showAddDebtDialog = false },
            onConfirm = { newDebt ->
                persistTrackedDebts(trackedDebts + newDebt)
                showAddDebtDialog = false
                onShowToast("بدهی ارزی «${newDebt.title}» ثبت شد.")
            }
        )
    }
}

@Composable
private fun AddCustomOfflineCurrencyDialog(
    onDismiss: () -> Unit,
    onConfirm: (CustomOfflineCurrency) -> Unit
) {
    var codeText by remember { mutableStateOf("") }
    var nameText by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تعریف ارز و نرخ سفارشی (آفلاین)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = codeText,
                    onValueChange = { codeText = it.uppercase(Locale.US).filter { ch -> ch.isLetterOrDigit() }.take(8) },
                    label = { Text("کد ارز (مثلاً CHF، SEK، COIN)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("simple_fx_custom_code_input")
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it.take(28) },
                    label = { Text("نام فارسی (مثلاً فرانک سوئیس یا سکه)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("simple_fx_custom_name_input")
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = cleanDecimalInput(it) },
                    label = { Text("نرخ هر ۱ واحد به تومان") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("simple_fx_custom_rate_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val code = codeText.trim().uppercase(Locale.US)
                    val rate = parsePositiveDouble(rateText)
                    if (code.isNotEmpty() && rate != null && rate > 0.0) {
                        onConfirm(
                            CustomOfflineCurrency(
                                code = code,
                                nameFa = nameText.trim().ifBlank { code },
                                symbol = code,
                                rateToToman = rate
                            )
                        )
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("simple_fx_custom_save_btn")
            ) {
                Text("افزودن ارز")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
private fun AddMultiCurrencyDebtDialog(
    currencies: List<OfflineCurrencyOption>,
    defaultCurrencyCode: String,
    onDismiss: () -> Unit,
    onConfirm: (OfflineMultiCurrencyDebtItem) -> Unit
) {
    var titleText by remember { mutableStateOf("") }
    var selectedCode by remember { mutableStateOf(defaultCurrencyCode) }
    var amountText by remember { mutableStateOf("") }

    val selectedOption = currencies.firstOrNull { it.code == selectedCode } ?: currencies.first()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "ثبت بدهی چندارزی جدید",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it.take(40) },
                    label = { Text("عنوان بدهی (مثلاً قرض دلاری)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    currencies.forEach { curr ->
                        FilterChip(
                            selected = selectedCode == curr.code,
                            onClick = { selectedCode = curr.code },
                            label = { Text("${curr.labelFa} (${curr.code})", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = cleanDecimalInput(it) },
                    label = { Text("مبلغ بدهی (${selectedOption.code})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = parsePositiveDouble(amountText)
                    if (amt != null && amt > 0.0) {
                        onConfirm(
                            OfflineMultiCurrencyDebtItem(
                                id = System.currentTimeMillis(),
                                title = titleText.trim().ifBlank { "بدهی ${selectedOption.labelFa}" },
                                currencyCode = selectedOption.code,
                                foreignAmount = amt,
                                entryRateToToman = selectedOption.rateToToman
                            )
                        )
                    }
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("ثبت بدهی")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

private fun cleanDecimalInput(raw: String): String {
    val eng = PersianCurrencyEngine.toEnglishDigits(raw)
        .replace('٫', '.')
        .replace(',', '.')
    var dotSeen = false
    return buildString {
        for (ch in eng) {
            when {
                ch.isDigit() -> append(ch)
                ch == '.' && !dotSeen -> {
                    dotSeen = true
                    append(ch)
                }
            }
        }
    }.take(14)
}

private fun parsePositiveDouble(raw: String): Double? {
    val cleaned = cleanDecimalInput(raw)
    if (cleaned.isEmpty() || cleaned == ".") return null
    return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
}
