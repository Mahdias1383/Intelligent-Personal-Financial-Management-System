package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.PersianCurrencyEngine
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToLong

/**
 * User-defined custom offline currency with a custom exchange rate relative to 1 Toman.
 */
data class CustomOfflineCurrency(
    val code: String,
    val nameFa: String,
    val symbol: String,
    val rateToToman: Double
)

/**
 * Unified currency entry used by the Simple Offline Currency Converter:
 * supports the base currency (`TOMAN`), all built-in [ForeignDebtCurrency] entries,
 * and arbitrary user-defined [CustomOfflineCurrency] definitions.
 */
data class OfflineCurrencyOption(
    val code: String,
    val labelFa: String,
    val symbol: String,
    val rateToToman: Double,
    val builtInCurrency: ForeignDebtCurrency? = null,
    val isCustom: Boolean = false,
    val isBaseToman: Boolean = false,
    val decimalPlaces: Int = 2
)

/**
 * Lightweight multi-currency debt entry managed with offline custom exchange rates.
 */
data class OfflineMultiCurrencyDebtItem(
    val id: Long,
    val title: String,
    val currencyCode: String,
    val foreignAmount: Double,
    val entryRateToToman: Double
)

/**
 * Live conversion result between any two currencies in the offline catalog.
 */
data class SimpleConversionQuote(
    val fromCurrency: OfflineCurrencyOption,
    val toCurrency: OfflineCurrencyOption,
    val inputAmount: Double,
    val convertedAmount: Double,
    val effectiveUnitRate: Double,
    val equivalentToman: Long,
    val formattedResultFa: String,
    val formattedUnitRateFa: String
)

/**
 * Valuation of a single multi-currency debt using the user's current custom offline exchange rates.
 */
data class EvaluatedSimpleMultiCurrencyDebt(
    val debt: OfflineMultiCurrencyDebtItem,
    val currencyOption: OfflineCurrencyOption,
    val currentRateToToman: Double,
    val currentEquivalentToman: Long,
    val entryEquivalentToman: Long,
    val fxVarianceToman: Long
)

/**
 * Aggregated portfolio impact of all tracked multi-currency debts combined with domestic debt.
 */
data class SimpleMultiCurrencyDebtSummary(
    val evaluatedDebts: List<EvaluatedSimpleMultiCurrencyDebt>,
    val totalForeignDebtToman: Long,
    val totalEntryDebtToman: Long,
    val totalFxVarianceToman: Long,
    val domesticRemainingDebtToman: Long,
    val combinedTotalDebtToman: Long
)

/**
 * Pure-JVM engine for the **Simple Offline Currency Converter & Custom Exchange Rate Manager**.
 *
 * Supports:
 * - Instant offline any-to-any conversion (`From` ↔ `To`) across Toman, built-in foreign currencies,
 *   and unlimited user-defined custom currencies/rates.
 * - Live valuation and FX variance tracking for multi-currency debts without any network access.
 * - Deterministic local serialization for custom currencies and multi-currency debts.
 */
object SimpleOfflineCurrencyConverterEngine {

    const val CODE_TOMAN = "TOMAN"

    fun buildCurrencyCatalog(
        manualRates: Map<ForeignDebtCurrency, Long>,
        customCurrencies: List<CustomOfflineCurrency> = emptyList()
    ): List<OfflineCurrencyOption> {
        val list = mutableListOf<OfflineCurrencyOption>()
        list += OfflineCurrencyOption(
            code = CODE_TOMAN,
            labelFa = "تومان",
            symbol = "ت",
            rateToToman = 1.0,
            builtInCurrency = null,
            isCustom = false,
            isBaseToman = true,
            decimalPlaces = 0
        )
        ForeignDebtCurrency.entries.forEach { curr ->
            val rate = (manualRates[curr] ?: curr.defaultManualRateToman).coerceAtLeast(1L).toDouble()
            list += OfflineCurrencyOption(
                code = curr.code,
                labelFa = curr.shortLabelFa,
                symbol = curr.symbol,
                rateToToman = rate,
                builtInCurrency = curr,
                isCustom = false,
                isBaseToman = false,
                decimalPlaces = curr.decimalPlaces
            )
        }
        val builtInCodes = list.map { it.code.uppercase(Locale.US) }.toSet()
        customCurrencies.forEach { custom ->
            val cleanCode = custom.code.trim().uppercase(Locale.US)
            if (cleanCode.isNotEmpty() && cleanCode !in builtInCodes && custom.rateToToman > 0.0) {
                list += OfflineCurrencyOption(
                    code = cleanCode,
                    labelFa = custom.nameFa.ifBlank { cleanCode },
                    symbol = custom.symbol.ifBlank { cleanCode },
                    rateToToman = custom.rateToToman,
                    builtInCurrency = null,
                    isCustom = true,
                    isBaseToman = false,
                    decimalPlaces = 2
                )
            }
        }
        return list
    }

    fun convert(
        amount: Double,
        fromCode: String,
        toCode: String,
        catalog: List<OfflineCurrencyOption>,
        displayUnit: CurrencyUnit = CurrencyUnit.TOMAN
    ): SimpleConversionQuote {
        val safeAmount = if (amount.isFinite()) amount.coerceAtLeast(0.0) else 0.0
        val from = catalog.firstOrNull { it.code.equals(fromCode, ignoreCase = true) }
            ?: catalog.firstOrNull { it.code == ForeignDebtCurrency.USD.code }
            ?: catalog.first()
        val to = catalog.firstOrNull { it.code.equals(toCode, ignoreCase = true) }
            ?: catalog.first()

        val fromRate = from.rateToToman.coerceAtLeast(0.000001)
        val toRate = to.rateToToman.coerceAtLeast(0.000001)

        val effectiveUnitRate = if (from.code.equals(to.code, ignoreCase = true)) {
            1.0
        } else {
            fromRate / toRate
        }
        val converted = safeAmount * effectiveUnitRate
        val equivalentToman = (safeAmount * fromRate).roundToLong().coerceAtLeast(0L)

        val formattedResult = if (to.isBaseToman) {
            PersianCurrencyEngine.formatAmount(
                amountToman = converted.roundToLong().coerceAtLeast(0L),
                unit = displayUnit,
                includeUnit = true
            )
        } else {
            "${formatNumberFa(converted, to.decimalPlaces)} ${to.labelFa} (${to.code})"
        }

        val unitRateRight = if (to.isBaseToman) {
            PersianCurrencyEngine.formatAmount(
                amountToman = effectiveUnitRate.roundToLong().coerceAtLeast(0L),
                unit = displayUnit,
                includeUnit = true
            )
        } else {
            "${formatNumberFa(effectiveUnitRate, 4)} ${to.code}"
        }
        val formattedUnitRate = "۱ ${from.code} = $unitRateRight"

        return SimpleConversionQuote(
            fromCurrency = from,
            toCurrency = to,
            inputAmount = safeAmount,
            convertedAmount = converted,
            effectiveUnitRate = effectiveUnitRate,
            equivalentToman = equivalentToman,
            formattedResultFa = formattedResult,
            formattedUnitRateFa = formattedUnitRate
        )
    }

    fun evaluateMultiCurrencyDebts(
        debts: List<OfflineMultiCurrencyDebtItem>,
        catalog: List<OfflineCurrencyOption>,
        domesticRemainingDebtToman: Long = 0L
    ): SimpleMultiCurrencyDebtSummary {
        val byCode = catalog.associateBy { it.code.uppercase(Locale.US) }
        val fallback = catalog.firstOrNull { it.code == ForeignDebtCurrency.USD.code } ?: catalog.first()

        val evaluated = debts.filter { it.foreignAmount > 0.0 }.map { debt ->
            val opt = byCode[debt.currencyCode.uppercase(Locale.US)] ?: OfflineCurrencyOption(
                code = debt.currencyCode.uppercase(Locale.US),
                labelFa = debt.currencyCode.uppercase(Locale.US),
                symbol = debt.currencyCode.uppercase(Locale.US),
                rateToToman = debt.entryRateToToman.coerceAtLeast(1.0),
                isCustom = true
            )
            val currentRate = opt.rateToToman.coerceAtLeast(0.000001)
            val entryRate = debt.entryRateToToman.coerceAtLeast(0.000001)
            val currentToman = (debt.foreignAmount * currentRate).roundToLong().coerceAtLeast(0L)
            val entryToman = (debt.foreignAmount * entryRate).roundToLong().coerceAtLeast(0L)
            EvaluatedSimpleMultiCurrencyDebt(
                debt = debt,
                currencyOption = opt,
                currentRateToToman = currentRate,
                currentEquivalentToman = currentToman,
                entryEquivalentToman = entryToman,
                fxVarianceToman = currentToman - entryToman
            )
        }

        val totalForeign = evaluated.sumOf { it.currentEquivalentToman }
        val totalEntry = evaluated.sumOf { it.entryEquivalentToman }
        val safeDomestic = domesticRemainingDebtToman.coerceAtLeast(0L)

        return SimpleMultiCurrencyDebtSummary(
            evaluatedDebts = evaluated,
            totalForeignDebtToman = totalForeign,
            totalEntryDebtToman = totalEntry,
            totalFxVarianceToman = totalForeign - totalEntry,
            domesticRemainingDebtToman = safeDomestic,
            combinedTotalDebtToman = safeDomestic + totalForeign
        )
    }

    fun formatNumberFa(value: Double, maxDecimals: Int = 2): String {
        val safe = if (value.isFinite()) value.coerceAtLeast(0.0) else 0.0
        val pattern = when (maxDecimals.coerceIn(0, 4)) {
            0 -> "#,##0"
            1 -> "#,##0.#"
            2 -> "#,##0.##"
            3 -> "#,##0.###"
            else -> "#,##0.####"
        }
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ','
            decimalSeparator = '.'
        }
        val raw = DecimalFormat(pattern, symbols).format(safe)
        val persian = PersianCurrencyEngine.toPersianDigits(raw).replace('.', '٫')
        return PersianCurrencyEngine.isolateLtr(persian)
    }

    private fun sanitize(raw: String): String =
        raw.replace("|", " ").replace("\n", " ").trim()

    fun serializeCustomCurrencies(items: List<CustomOfflineCurrency>): String {
        if (items.isEmpty()) return ""
        return items.joinToString("\n") { item ->
            listOf(
                sanitize(item.code).uppercase(Locale.US),
                sanitize(item.nameFa),
                sanitize(item.symbol),
                item.rateToToman.toString()
            ).joinToString("|")
        }
    }

    fun deserializeCustomCurrencies(raw: String?): List<CustomOfflineCurrency> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size >= 4) {
                val code = parts[0].trim().uppercase(Locale.US)
                val rate = parts[3].trim().toDoubleOrNull() ?: 0.0
                if (code.isNotEmpty() && rate > 0.0) {
                    CustomOfflineCurrency(
                        code = code,
                        nameFa = parts[1].trim().ifBlank { code },
                        symbol = parts[2].trim().ifBlank { code },
                        rateToToman = rate
                    )
                } else null
            } else null
        }
    }

    fun serializeDebts(items: List<OfflineMultiCurrencyDebtItem>): String {
        if (items.isEmpty()) return ""
        return items.joinToString("\n") { item ->
            listOf(
                item.id.toString(),
                sanitize(item.title),
                sanitize(item.currencyCode).uppercase(Locale.US),
                item.foreignAmount.toString(),
                item.entryRateToToman.toString()
            ).joinToString("|")
        }
    }

    fun deserializeDebts(raw: String?): List<OfflineMultiCurrencyDebtItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size >= 5) {
                val id = parts[0].trim().toLongOrNull() ?: return@mapNotNull null
                val title = parts[1].trim().ifBlank { "بدهی ارزی" }
                val code = parts[2].trim().uppercase(Locale.US)
                val amt = parts[3].trim().toDoubleOrNull() ?: 0.0
                val rate = parts[4].trim().toDoubleOrNull() ?: 0.0
                if (code.isNotEmpty() && amt > 0.0 && rate > 0.0) {
                    OfflineMultiCurrencyDebtItem(
                        id = id,
                        title = title,
                        currencyCode = code,
                        foreignAmount = amt,
                        entryRateToToman = rate
                    )
                } else null
            } else null
        }
    }
}
