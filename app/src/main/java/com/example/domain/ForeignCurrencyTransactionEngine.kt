package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryIconKey
import kotlin.math.roundToLong

enum class ForeignTransactionKind(
    val labelFa: String,
    val shortLabelFa: String,
    val descriptionFa: String,
    val accentColorHex: Long
) {
    EXPENSE(
        labelFa = "هزینه / خرید ارزی",
        shortLabelFa = "هزینه ارزی",
        descriptionFa = "تبدیل خودکار به تومان، ثبت در تاریخچه هزینه‌ها و کسر از بودجه ماهانه",
        accentColorHex = 0xFFEF4444
    ),
    DEBT_LIABILITY(
        labelFa = "بدهی / تعهد ارزی",
        shortLabelFa = "بدهی ارزی",
        descriptionFa = "ثبت به عنوان تعهد پرداختی با معادل تومانی قفل‌شده بر اساس نرخ دستی",
        accentColorHex = 0xFFF59E0B
    ),
    INCOME_RECEIVABLE(
        labelFa = "دریافتی / طلب ارزی",
        shortLabelFa = "دریافتی ارزی",
        descriptionFa = "ثبت به عنوان طلب یا دریافتی ارزی معادل‌سازی‌شده به واحد پول محلی",
        accentColorHex = 0xFF10B981
    );

    companion object {
        fun fromName(raw: String): ForeignTransactionKind {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPENSE
        }
    }
}

/**
 * Result of automatically converting a foreign-currency transaction into the local currency
 * (Toman & Rial) using a manually configured exchange rate.
 */
data class ConvertedForeignTransactionResult(
    val cleanTitle: String,
    val currency: ForeignDebtCurrency,
    val foreignAmount: Double,
    val manualRateToman: Long,
    val convertedAmountToman: Long,
    val convertedAmountRial: Long,
    val formattedForeignAmountFa: String,
    val formattedManualRateFa: String,
    val auditNoteFa: String
)

/**
 * Persistent record of a foreign-currency transaction recorded by the user, preserving both
 * the original foreign amount and the manually set exchange rate used at recording time.
 */
data class RecordedForeignTransactionRecord(
    val id: Long,
    val titleFa: String,
    val currency: ForeignDebtCurrency,
    val foreignAmount: Double,
    val manualRateToman: Long,
    val convertedAmountToman: Long,
    val kind: ForeignTransactionKind,
    val budgetCategoryIconKey: BudgetCategoryIconKey,
    val dateJalali: String,
    val note: String = "",
    val linkedObligationId: Long? = null
)

data class ForeignCurrencySpendBreakdown(
    val currency: ForeignDebtCurrency,
    val transactionCount: Int,
    val totalForeignAmount: Double,
    val totalRecordedLocalToman: Long,
    val totalRevaluedLocalToman: Long,
    val fxDeltaToman: Long
)

data class ForeignTransactionsPortfolioSummary(
    val records: List<RecordedForeignTransactionRecord>,
    val totalCount: Int,
    val totalExpensesToman: Long,
    val totalDebtsToman: Long,
    val totalIncomeToman: Long,
    val totalRecordedVolumeToman: Long,
    val totalRevaluedVolumeToman: Long,
    val totalFxDeltaToman: Long,
    val breakdownByCurrency: List<ForeignCurrencySpendBreakdown>
)

/**
 * Pure domain engine for recording transactions in foreign currencies while automatically
 * converting them into local currency (Toman / Rial) using user-defined manual exchange rates.
 */
object ForeignCurrencyTransactionEngine {

    fun convertTransaction(
        title: String,
        currency: ForeignDebtCurrency,
        foreignAmount: Double,
        manualRateToman: Long,
        kind: ForeignTransactionKind,
        note: String = "",
        displayUnit: CurrencyUnit = CurrencyUnit.TOMAN
    ): ConvertedForeignTransactionResult {
        val safeForeign = foreignAmount.coerceAtLeast(0.0)
        val safeRate = manualRateToman.coerceAtLeast(1L)
        val convertedToman = OfflineCurrencyDebtConverterEngine.convertForeignToToman(
            foreignAmount = safeForeign,
            manualRateToman = safeRate
        )
        val convertedRial = convertedToman * 10L
        val formattedForeign = OfflineCurrencyDebtConverterEngine.formatForeignAmount(
            amount = safeForeign,
            currency = currency
        )
        val formattedRate = OfflineCurrencyDebtConverterEngine.formatExchangeRate(
            rateToman = safeRate,
            displayUnit = displayUnit,
            privacyMasked = false
        )
        val cleanTitle = title.trim().ifBlank { "${kind.shortLabelFa} ($formattedForeign)" }
        val baseAudit = "تراکنش ارزی: $formattedForeign با نرخ دستی $formattedRate"
        val auditNote = if (note.isBlank()) baseAudit else "$baseAudit • ${note.trim()}"

        return ConvertedForeignTransactionResult(
            cleanTitle = cleanTitle,
            currency = currency,
            foreignAmount = safeForeign,
            manualRateToman = safeRate,
            convertedAmountToman = convertedToman,
            convertedAmountRial = convertedRial,
            formattedForeignAmountFa = formattedForeign,
            formattedManualRateFa = formattedRate,
            auditNoteFa = auditNote
        )
    }

    fun calculateRevaluedLocalToman(
        record: RecordedForeignTransactionRecord,
        currentManualRates: Map<ForeignDebtCurrency, Long>
    ): Long {
        val currentRate = (currentManualRates[record.currency] ?: record.manualRateToman).coerceAtLeast(1L)
        return OfflineCurrencyDebtConverterEngine.convertForeignToToman(
            foreignAmount = record.foreignAmount,
            manualRateToman = currentRate
        )
    }

    fun summarizeTransactions(
        records: List<RecordedForeignTransactionRecord>,
        currentManualRates: Map<ForeignDebtCurrency, Long>
    ): ForeignTransactionsPortfolioSummary {
        val ordered = records.sortedWith(
            compareByDescending<RecordedForeignTransactionRecord> { JalaliCalendarEngine.normalizeJalaliDate(it.dateJalali) }
                .thenByDescending { it.id }
        )
        val expenses = ordered.filter { it.kind == ForeignTransactionKind.EXPENSE }.sumOf { it.convertedAmountToman }
        val debts = ordered.filter { it.kind == ForeignTransactionKind.DEBT_LIABILITY }.sumOf { it.convertedAmountToman }
        val income = ordered.filter { it.kind == ForeignTransactionKind.INCOME_RECEIVABLE }.sumOf { it.convertedAmountToman }
        val totalRecorded = ordered.sumOf { it.convertedAmountToman }
        val totalRevalued = ordered.sumOf { calculateRevaluedLocalToman(it, currentManualRates) }

        val breakdown = ordered
            .groupBy { it.currency }
            .map { (currency, list) ->
                val recordedSum = list.sumOf { it.convertedAmountToman }
                val revaluedSum = list.sumOf { calculateRevaluedLocalToman(it, currentManualRates) }
                ForeignCurrencySpendBreakdown(
                    currency = currency,
                    transactionCount = list.size,
                    totalForeignAmount = list.sumOf { it.foreignAmount },
                    totalRecordedLocalToman = recordedSum,
                    totalRevaluedLocalToman = revaluedSum,
                    fxDeltaToman = revaluedSum - recordedSum
                )
            }
            .sortedByDescending { it.totalRecordedLocalToman }

        return ForeignTransactionsPortfolioSummary(
            records = ordered,
            totalCount = ordered.size,
            totalExpensesToman = expenses,
            totalDebtsToman = debts,
            totalIncomeToman = income,
            totalRecordedVolumeToman = totalRecorded,
            totalRevaluedVolumeToman = totalRevalued,
            totalFxDeltaToman = totalRevalued - totalRecorded,
            breakdownByCurrency = breakdown
        )
    }

    private fun sanitizeField(raw: String): String {
        return raw.replace("|", " ").replace("\n", " ").trim()
    }

    fun serializeTransactions(records: List<RecordedForeignTransactionRecord>): String {
        if (records.isEmpty()) return "EMPTY"
        return records.joinToString(separator = "\n") { rec ->
            listOf(
                rec.id.toString(),
                sanitizeField(rec.titleFa),
                rec.currency.code,
                rec.foreignAmount.toString(),
                rec.manualRateToman.toString(),
                rec.convertedAmountToman.toString(),
                rec.kind.name,
                rec.budgetCategoryIconKey.name,
                sanitizeField(rec.dateJalali),
                sanitizeField(rec.note),
                (rec.linkedObligationId ?: -1L).toString()
            ).joinToString(separator = "|")
        }
    }

    fun deserializeTransactions(serialized: String?): List<RecordedForeignTransactionRecord> {
        if (serialized.isNullOrBlank() || serialized == "EMPTY") return emptyList()
        return try {
            val result = mutableListOf<RecordedForeignTransactionRecord>()
            val lines = serialized.lines().filter { it.isNotBlank() }
            for ((idx, line) in lines.withIndex()) {
                val parts = line.split("|")
                if (parts.size >= 10) {
                    val currency = ForeignDebtCurrency.fromCode(parts[2])
                    val foreignAmt = (parts[3].toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val rate = (parts[4].toLongOrNull() ?: currency.defaultManualRateToman).coerceAtLeast(1L)
                    val converted = parts[5].toLongOrNull()
                        ?: (foreignAmt * rate.toDouble()).roundToLong().coerceAtLeast(0L)
                    val kind = ForeignTransactionKind.fromName(parts[6])
                    val budgetKey = runCatching { BudgetCategoryIconKey.valueOf(parts[7]) }
                        .getOrDefault(BudgetCategoryIconKey.OTHER)
                    val linkedObId = parts.getOrNull(10)?.toLongOrNull()?.takeIf { it > 0L }

                    result += RecordedForeignTransactionRecord(
                        id = parts[0].toLongOrNull() ?: (idx + 1L),
                        titleFa = parts[1].ifBlank { "${kind.shortLabelFa} (${currency.shortLabelFa})" },
                        currency = currency,
                        foreignAmount = foreignAmt,
                        manualRateToman = rate,
                        convertedAmountToman = converted,
                        kind = kind,
                        budgetCategoryIconKey = budgetKey,
                        dateJalali = parts[8].ifBlank { JalaliCalendarEngine.todayJalali() },
                        note = parts[9],
                        linkedObligationId = linkedObId
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun formatInverseLocalToForeignHint(
        localSampleToman: Long = 1_000_000L,
        currency: ForeignDebtCurrency,
        manualRateToman: Long,
        displayUnit: CurrencyUnit = CurrencyUnit.TOMAN
    ): String {
        val foreignEq = OfflineCurrencyDebtConverterEngine.convertTomanToForeign(
            amountToman = localSampleToman,
            manualRateToman = manualRateToman
        )
        val localFa = PersianCurrencyEngine.formatAmount(localSampleToman, displayUnit, includeUnit = true)
        val foreignFa = OfflineCurrencyDebtConverterEngine.formatForeignAmount(foreignEq, currency)
        return "هر $localFa ≈ $foreignFa"
    }
}
