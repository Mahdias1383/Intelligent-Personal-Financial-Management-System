package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SubRecordType
import kotlin.math.roundToInt

/**
 * Custom user-assignable label/tag for individual financial transactions
 * (e.g., Business / کسب‌وکار, Personal / شخصی, Emergency / اضطراری, or custom tags).
 */
data class TransactionLabelTag(
    val id: String,
    val nameFa: String,
    val englishHint: String = "",
    val colorHex: Long = 0xFF35B8AB,
    val isPreset: Boolean = false
)

/**
 * Source domain category for a unified individual transaction in the tagging and spending report engine.
 */
enum class TransactionTagSourceType(
    val labelFa: String,
    val keyPrefix: String,
    val colorHex: Long
) {
    INSTALLMENT("قسط وام و تعهد", "INST", 0xFF35B8AB),
    LEDGER_SUB_RECORD("تراکنش دفتری / پرداخت جزئی", "LEDGER", 0xFF4DA3B8),
    BUDGET_EXPENSE("هزینه دسته‌بندی بودجه", "BUDGET", 0xFFDAB978),
    RECURRING_BILL("قبض و اشتراک دوره‌ای", "BILL", 0xFFA78BFA),
    FOREIGN_TRANSACTION("تراکنش ارزی", "FX", 0xFFF59E0B),
    CALENDAR_EVENT("رویداد مالی و چک", "EVENT", 0xFFE07A86)
}

/**
 * Filter matching strategy when filtering spending reports by one or more selected tags.
 */
enum class TagFilterMatchMode(val labelFa: String) {
    ANY_TAG("حداقل یک برچسب"),
    ALL_TAGS("شامل همه برچسب‌ها"),
    UNTAGGED_ONLY("بدون برچسب")
}

/**
 * Persisted offline state holding all available custom/preset labels and per-transaction tag assignments.
 */
data class TransactionCustomTagState(
    val tags: List<TransactionLabelTag> = TransactionCustomTagEngine.defaultStarterTags(),
    val assignments: Map<String, List<String>> = emptyMap()
)

/**
 * Unified representation of an individual financial transaction with its assigned custom labels.
 */
data class TaggableTransactionItem(
    val transactionKey: String,
    val sourceType: TransactionTagSourceType,
    val titleFa: String,
    val subtitleFa: String,
    val dateJalali: String,
    val amountToman: Long,
    val paidAmountToman: Long,
    val remainingAmountToman: Long,
    val isPaid: Boolean,
    val assignedTagIds: List<String>,
    val assignedTags: List<TransactionLabelTag>
)

/**
 * Aggregated spending statistics for a single custom label/tag.
 */
data class TagSpendingBreakdownRow(
    val tag: TransactionLabelTag,
    val transactionCount: Int,
    val totalSpendingToman: Long,
    val paidAmountToman: Long,
    val remainingAmountToman: Long,
    val sharePercent: Int
)

/**
 * Complete reactive report powering tag-filtered spending analytics, distribution charts,
 * and tag-scoped CSV exports.
 */
data class TagFilteredSpendingReport(
    val allTags: List<TransactionLabelTag>,
    val selectedTagIds: Set<String>,
    val matchMode: TagFilterMatchMode,
    val allTransactionsCount: Int,
    val taggedTransactionsCount: Int,
    val untaggedTransactionsCount: Int,
    val filteredTransactions: List<TaggableTransactionItem>,
    val filteredTotalSpendingToman: Long,
    val filteredPaidAmountToman: Long,
    val filteredRemainingAmountToman: Long,
    val allTransactionsTotalSpendingToman: Long,
    val filteredShareOfAllSpendingPercent: Int,
    val tagBreakdowns: List<TagSpendingBreakdownRow>,
    val untaggedSpendingToman: Long,
    val dominantTag: TagSpendingBreakdownRow?
)

/**
 * Pure domain engine for managing custom labels/tags on individual transactions,
 * building tag-filtered spending reports, exporting filtered CSV audits, and
 * persisting tag configurations offline.
 */
object TransactionCustomTagEngine {

    val CUSTOM_TAG_COLOR_PALETTE: List<Long> = listOf(
        0xFF35B8AB, // Emerald Teal
        0xFFDAB978, // Warm Gold
        0xFFE07A86, // Coral Crimson
        0xFF4DA3B8, // Ocean Cyan
        0xFFA78BFA, // Amethyst Violet
        0xFFF59E0B, // Amber Orange
        0xFF53C9BD, // Mint Turquoise
        0xFFEC4899  // Rose Magenta
    )

    fun defaultStarterTags(): List<TransactionLabelTag> = listOf(
        TransactionLabelTag(
            id = "business",
            nameFa = "کسب‌وکار",
            englishHint = "Business",
            colorHex = 0xFF4DA3B8,
            isPreset = true
        ),
        TransactionLabelTag(
            id = "personal",
            nameFa = "شخصی",
            englishHint = "Personal",
            colorHex = 0xFF35B8AB,
            isPreset = true
        ),
        TransactionLabelTag(
            id = "emergency",
            nameFa = "اضطراری",
            englishHint = "Emergency",
            colorHex = 0xFFE07A86,
            isPreset = true
        ),
        TransactionLabelTag(
            id = "family",
            nameFa = "خانواده",
            englishHint = "Family",
            colorHex = 0xFFDAB978,
            isPreset = true
        ),
        TransactionLabelTag(
            id = "tax_deductible",
            nameFa = "مالیاتی",
            englishHint = "Tax",
            colorHex = 0xFFA78BFA,
            isPreset = true
        ),
        TransactionLabelTag(
            id = "travel",
            nameFa = "سفر",
            englishHint = "Travel",
            colorHex = 0xFF53C9BD,
            isPreset = true
        ),
        TransactionLabelTag(
            id = "health",
            nameFa = "درمان و سلامت",
            englishHint = "Health",
            colorHex = 0xFFEC4899,
            isPreset = true
        ),
        TransactionLabelTag(
            id = "project",
            nameFa = "پروژه",
            englishHint = "Project",
            colorHex = 0xFFF59E0B,
            isPreset = true
        )
    )

    fun defaultState(): TransactionCustomTagState = TransactionCustomTagState(
        tags = defaultStarterTags(),
        assignments = emptyMap()
    )

    fun keyForInstallment(id: Long): String = "${TransactionTagSourceType.INSTALLMENT.keyPrefix}-$id"
    fun keyForSubRecord(id: Long): String = "${TransactionTagSourceType.LEDGER_SUB_RECORD.keyPrefix}-$id"
    fun keyForBudgetCategory(id: Long): String = "${TransactionTagSourceType.BUDGET_EXPENSE.keyPrefix}-$id"
    fun keyForRecurringBill(id: Long): String = "${TransactionTagSourceType.RECURRING_BILL.keyPrefix}-$id"
    fun keyForForeignTransaction(id: Long): String = "${TransactionTagSourceType.FOREIGN_TRANSACTION.keyPrefix}-$id"
    fun keyForEvent(id: Long): String = "${TransactionTagSourceType.CALENDAR_EVENT.keyPrefix}-$id"

    /**
     * Validates and adds a new user-created custom label/tag.
     * Returns updated state + created tag, or null if the name is blank or duplicates an existing tag.
     */
    fun createCustomTag(
        currentState: TransactionCustomTagState,
        rawName: String,
        colorHex: Long = CUSTOM_TAG_COLOR_PALETTE.first(),
        englishHint: String = ""
    ): Pair<TransactionCustomTagState, TransactionLabelTag>? {
        val cleanName = rawName.trim().replace(Regex("\\s+"), " ").take(28)
        if (cleanName.isBlank()) return null

        val duplicate = currentState.tags.any { existing ->
            existing.nameFa.equals(cleanName, ignoreCase = true) ||
                (existing.englishHint.isNotBlank() && existing.englishHint.equals(cleanName, ignoreCase = true))
        }
        if (duplicate) return null

        val slug = cleanName
            .lowercase()
            .replace(Regex("[^a-z0-9\u0600-\u06FF]+"), "_")
            .trim('_')
            .ifBlank { "tag" }
        var candidateId = "custom_${slug}_${currentState.tags.size + 1}"
        var suffix = 2
        while (currentState.tags.any { it.id == candidateId }) {
            candidateId = "custom_${slug}_${currentState.tags.size + suffix}"
            suffix++
        }

        val newTag = TransactionLabelTag(
            id = candidateId,
            nameFa = cleanName,
            englishHint = englishHint.trim(),
            colorHex = colorHex,
            isPreset = false
        )
        val updatedState = currentState.copy(tags = currentState.tags + newTag)
        return updatedState to newTag
    }

    /**
     * Deletes a custom (non-preset) label and removes it from all transaction assignments.
     */
    fun deleteCustomTag(
        currentState: TransactionCustomTagState,
        tagId: String
    ): TransactionCustomTagState {
        val target = currentState.tags.firstOrNull { it.id == tagId } ?: return currentState
        if (target.isPreset) return currentState

        val updatedTags = currentState.tags.filterNot { it.id == tagId }
        val updatedAssignments = currentState.assignments
            .mapValues { (_, list) -> list.filterNot { it == tagId } }
            .filterValues { it.isNotEmpty() }

        return currentState.copy(
            tags = updatedTags,
            assignments = updatedAssignments
        )
    }

    /**
     * Replaces the set of custom tags assigned to an individual transaction.
     */
    fun assignTagsToTransaction(
        currentState: TransactionCustomTagState,
        transactionKey: String,
        tagIds: Collection<String>
    ): TransactionCustomTagState {
        if (transactionKey.isBlank()) return currentState
        val validTagIds = currentState.tags.map { it.id }.toSet()
        val sanitized = tagIds.filter { it in validTagIds }.distinct()
        val updated = currentState.assignments.toMutableMap()
        if (sanitized.isEmpty()) {
            updated.remove(transactionKey)
        } else {
            updated[transactionKey] = sanitized
        }
        return currentState.copy(assignments = updated)
    }

    /**
     * Toggles a single label/tag on or off for an individual transaction.
     */
    fun toggleTagOnTransaction(
        currentState: TransactionCustomTagState,
        transactionKey: String,
        tagId: String
    ): TransactionCustomTagState {
        val current = currentState.assignments[transactionKey].orEmpty()
        val next = if (tagId in current) {
            current.filterNot { it == tagId }
        } else {
            current + tagId
        }
        return assignTagsToTransaction(currentState, transactionKey, next)
    }

    /**
     * Resolves human-readable tag names for a specific transaction key (used by CSV/PDF exports).
     */
    fun resolveTagsForKey(
        state: TransactionCustomTagState,
        transactionKey: String
    ): List<TransactionLabelTag> {
        val tagById = state.tags.associateBy { it.id }
        return state.assignments[transactionKey].orEmpty().mapNotNull { tagById[it] }
    }

    /**
     * Compiles all individual financial transactions across installments, ledger sub-records,
     * monthly budget expenses, recurring bills, foreign-currency transactions, and calendar events
     * into a unified taggable list sorted newest-first.
     */
    fun buildTaggableTransactions(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        subRecords: List<LedgerSubRecordEntity>,
        counterparties: List<CounterpartyEntity>,
        budgetCategories: List<BudgetCategoryEntity> = emptyList(),
        recurringBills: List<RecurringBillEntity> = emptyList(),
        foreignTransactions: List<RecordedForeignTransactionRecord> = emptyList(),
        events: List<EventEntity> = emptyList(),
        tagState: TransactionCustomTagState = defaultState()
    ): List<TaggableTransactionItem> {
        val obById = obligations.associateBy { it.id }
        val cpById = counterparties.associateBy { it.id }
        val tagById = tagState.tags.associateBy { it.id }

        fun resolveAssigned(key: String): Pair<List<String>, List<TransactionLabelTag>> {
            val ids = tagState.assignments[key].orEmpty().filter { it in tagById }
            return ids to ids.mapNotNull { tagById[it] }
        }

        val items = mutableListOf<TaggableTransactionItem>()

        // 1. Individual Installments (spending outflows only; excludes receivables)
        installments.forEach { inst ->
            val ob = obById[inst.obligationId]
            if (ob?.categoryEnum?.isReceivable == true) return@forEach
            val cp = ob?.let { cpById[it.counterpartyId] }
            val key = keyForInstallment(inst.id)
            val (tagIds, tags) = resolveAssigned(key)
            val effectiveDate = inst.paidDateJalali.takeIf { it.isNotBlank() } ?: inst.dueDateJalali
            items += TaggableTransactionItem(
                transactionKey = key,
                sourceType = TransactionTagSourceType.INSTALLMENT,
                titleFa = inst.title.ifBlank { ob?.title ?: "قسط شماره ${inst.installmentNumber}" },
                subtitleFa = listOfNotNull(
                    cp?.name?.takeIf { it.isNotBlank() },
                    ob?.title?.takeIf { it.isNotBlank() && it != inst.title }
                ).joinToString(" • ").ifBlank { "قسط تعهد مالی" },
                dateJalali = effectiveDate,
                amountToman = inst.effectiveTotalToman,
                paidAmountToman = inst.paidAmountToman,
                remainingAmountToman = inst.remainingToman,
                isPaid = inst.statusEnum == InstallmentStatus.PAID,
                assignedTagIds = tagIds,
                assignedTags = tags
            )
        }

        // 2. Individual Ledger Sub-Records / Partial Payments
        subRecords.forEach { sub ->
            val ob = obById[sub.obligationId]
            val cp = ob?.let { cpById[it.counterpartyId] }
            val key = keyForSubRecord(sub.id)
            val (tagIds, tags) = resolveAssigned(key)
            val isPayment = sub.recordTypeEnum == SubRecordType.PAYMENT
            items += TaggableTransactionItem(
                transactionKey = key,
                sourceType = TransactionTagSourceType.LEDGER_SUB_RECORD,
                titleFa = sub.title.ifBlank { if (isPayment) "پرداخت موردی" else "ثبت هزینه دفتری" },
                subtitleFa = listOfNotNull(
                    cp?.name?.takeIf { it.isNotBlank() },
                    ob?.title?.takeIf { it.isNotBlank() }
                ).joinToString(" • ").ifBlank { sub.recordTypeEnum.labelFa },
                dateJalali = sub.dateJalali,
                amountToman = sub.amountToman,
                paidAmountToman = if (isPayment) sub.amountToman else 0L,
                remainingAmountToman = if (isPayment) 0L else sub.amountToman,
                isPaid = isPayment,
                assignedTagIds = tagIds,
                assignedTags = tags
            )
        }

        // 3. Monthly Budget Category Expenses (only categories with spending > 0)
        budgetCategories.filter { it.actualSpentToman > 0L }.forEach { cat ->
            val key = keyForBudgetCategory(cat.id)
            val (tagIds, tags) = resolveAssigned(key)
            items += TaggableTransactionItem(
                transactionKey = key,
                sourceType = TransactionTagSourceType.BUDGET_EXPENSE,
                titleFa = "هزینه ${cat.name}",
                subtitleFa = "بودجه ماهانه ${cat.yearMonthJalali} • سقف ${PersianCurrencyEngine.formatAmount(cat.monthlyLimitToman, CurrencyUnit.TOMAN)}",
                dateJalali = cat.createdAtJalali.takeIf { it.isNotBlank() } ?: "${cat.yearMonthJalali}/01",
                amountToman = cat.actualSpentToman,
                paidAmountToman = cat.actualSpentToman,
                remainingAmountToman = 0L,
                isPaid = true,
                assignedTagIds = tagIds,
                assignedTags = tags
            )
        }

        // 4. Active Recurring Monthly Bills
        recurringBills.filter { it.isActive }.forEach { bill ->
            val key = keyForRecurringBill(bill.id)
            val (tagIds, tags) = resolveAssigned(key)
            val todayParsed = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
            val currentYm = JalaliCalendarEngine.formatMonthPrefix(todayParsed.year, todayParsed.month)
            val isPaidThisMonth = bill.lastPaidYearMonthJalali == currentYm
            val dueDayStr = bill.dueDayOfMonth.coerceIn(1, 30).toString().padStart(2, '0')
            items += TaggableTransactionItem(
                transactionKey = key,
                sourceType = TransactionTagSourceType.RECURRING_BILL,
                titleFa = bill.title,
                subtitleFa = "${bill.categoryEnum.shortBadgeFa} • ${bill.billingCycleEnum.labelFa}",
                dateJalali = "$currentYm/$dueDayStr",
                amountToman = bill.amountToman,
                paidAmountToman = if (isPaidThisMonth) bill.amountToman else 0L,
                remainingAmountToman = if (isPaidThisMonth) 0L else bill.amountToman,
                isPaid = isPaidThisMonth,
                assignedTagIds = tagIds,
                assignedTags = tags
            )
        }

        // 5. Foreign Currency Transactions (expenses and debts)
        foreignTransactions.filter { it.kind != ForeignTransactionKind.INCOME_RECEIVABLE }.forEach { fx ->
            val key = keyForForeignTransaction(fx.id)
            val (tagIds, tags) = resolveAssigned(key)
            val foreignFormatted = OfflineCurrencyDebtConverterEngine.formatForeignAmount(
                fx.foreignAmount,
                fx.currency
            )
            val isExpense = fx.kind == ForeignTransactionKind.EXPENSE
            items += TaggableTransactionItem(
                transactionKey = key,
                sourceType = TransactionTagSourceType.FOREIGN_TRANSACTION,
                titleFa = fx.titleFa,
                subtitleFa = "$foreignFormatted • ${fx.kind.labelFa}",
                dateJalali = fx.dateJalali,
                amountToman = fx.convertedAmountToman,
                paidAmountToman = if (isExpense) fx.convertedAmountToman else 0L,
                remainingAmountToman = if (isExpense) 0L else fx.convertedAmountToman,
                isPaid = isExpense,
                assignedTagIds = tagIds,
                assignedTags = tags
            )
        }

        // 6. Calendar Financial Events with positive amounts (excluding events already tied to an installment)
        events.filter { it.amountToman > 0L && it.installmentId == null }.forEach { ev ->
            val key = keyForEvent(ev.id)
            val (tagIds, tags) = resolveAssigned(key)
            items += TaggableTransactionItem(
                transactionKey = key,
                sourceType = TransactionTagSourceType.CALENDAR_EVENT,
                titleFa = ev.title,
                subtitleFa = listOfNotNull(
                    ev.eventTypeEnum.badgeFa,
                    ev.counterpartyName.takeIf { it.isNotBlank() }
                ).joinToString(" • "),
                dateJalali = ev.dateJalali,
                amountToman = ev.amountToman,
                paidAmountToman = if (ev.isCompleted) ev.amountToman else 0L,
                remainingAmountToman = if (ev.isCompleted) 0L else ev.amountToman,
                isPaid = ev.isCompleted,
                assignedTagIds = tagIds,
                assignedTags = tags
            )
        }

        return items.sortedWith(
            compareByDescending<TaggableTransactionItem> { it.dateJalali }
                .thenByDescending { it.amountToman }
                .thenBy { it.transactionKey }
        )
    }

    /**
     * Filters individual transactions by custom labels/tags, match mode, source type, and search query,
     * and computes a comprehensive spending breakdown by tag.
     */
    fun buildTagFilteredSpendingReport(
        transactions: List<TaggableTransactionItem>,
        tagState: TransactionCustomTagState,
        selectedTagIds: Set<String> = emptySet(),
        matchMode: TagFilterMatchMode = TagFilterMatchMode.ANY_TAG,
        sourceFilter: TransactionTagSourceType? = null,
        searchQuery: String = ""
    ): TagFilteredSpendingReport {
        val scopedBySource = if (sourceFilter == null) {
            transactions
        } else {
            transactions.filter { it.sourceType == sourceFilter }
        }

        val normalizedQuery = PersianCurrencyEngine.toEnglishDigits(searchQuery).trim().lowercase()
        val scopedByQuery = if (normalizedQuery.isEmpty()) {
            scopedBySource
        } else {
            scopedBySource.filter { item ->
                item.titleFa.lowercase().contains(normalizedQuery) ||
                    item.subtitleFa.lowercase().contains(normalizedQuery) ||
                    item.dateJalali.contains(normalizedQuery) ||
                    item.assignedTags.any { tag ->
                        tag.nameFa.lowercase().contains(normalizedQuery) ||
                            tag.englishHint.lowercase().contains(normalizedQuery)
                    }
            }
        }

        val filtered = when {
            matchMode == TagFilterMatchMode.UNTAGGED_ONLY ->
                scopedByQuery.filter { it.assignedTagIds.isEmpty() }

            selectedTagIds.isEmpty() ->
                scopedByQuery

            matchMode == TagFilterMatchMode.ALL_TAGS ->
                scopedByQuery.filter { item ->
                    selectedTagIds.all { reqId -> reqId in item.assignedTagIds }
                }

            else -> // ANY_TAG
                scopedByQuery.filter { item ->
                    item.assignedTagIds.any { it in selectedTagIds }
                }
        }

        val allTotalSpending = scopedByQuery.sumOf { it.amountToman }
        val filteredTotalSpending = filtered.sumOf { it.amountToman }
        val filteredPaid = filtered.sumOf { it.paidAmountToman }
        val filteredRemaining = filtered.sumOf { it.remainingAmountToman }
        val sharePct = if (allTotalSpending > 0L) {
            ((filteredTotalSpending.toDouble() / allTotalSpending.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        val taggedCount = scopedByQuery.count { it.assignedTagIds.isNotEmpty() }
        val untaggedItems = scopedByQuery.filter { it.assignedTagIds.isEmpty() }
        val untaggedSpending = untaggedItems.sumOf { it.amountToman }

        val breakdowns = tagState.tags.map { tag ->
            val matching = scopedByQuery.filter { tag.id in it.assignedTagIds }
            val spending = matching.sumOf { it.amountToman }
            val paid = matching.sumOf { it.paidAmountToman }
            val remaining = matching.sumOf { it.remainingAmountToman }
            val tagShare = if (allTotalSpending > 0L) {
                ((spending.toDouble() / allTotalSpending.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
            } else {
                0
            }
            TagSpendingBreakdownRow(
                tag = tag,
                transactionCount = matching.size,
                totalSpendingToman = spending,
                paidAmountToman = paid,
                remainingAmountToman = remaining,
                sharePercent = tagShare
            )
        }.sortedWith(
            compareByDescending<TagSpendingBreakdownRow> { it.totalSpendingToman }
                .thenByDescending { it.transactionCount }
                .thenBy { !it.tag.isPreset }
        )

        val dominant = breakdowns.firstOrNull { it.transactionCount > 0 && it.totalSpendingToman > 0L }

        return TagFilteredSpendingReport(
            allTags = tagState.tags,
            selectedTagIds = selectedTagIds,
            matchMode = matchMode,
            allTransactionsCount = scopedByQuery.size,
            taggedTransactionsCount = taggedCount,
            untaggedTransactionsCount = untaggedItems.size,
            filteredTransactions = filtered,
            filteredTotalSpendingToman = filteredTotalSpending,
            filteredPaidAmountToman = filteredPaid,
            filteredRemainingAmountToman = filteredRemaining,
            allTransactionsTotalSpendingToman = allTotalSpending,
            filteredShareOfAllSpendingPercent = sharePct,
            tagBreakdowns = breakdowns,
            untaggedSpendingToman = untaggedSpending,
            dominantTag = dominant
        )
    }

    /**
     * Exports the tag-filtered spending report to an RFC-4180 compliant UTF-8 BOM CSV string.
     */
    fun exportFilteredReportToCsv(
        report: TagFilteredSpendingReport,
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN
    ): String {
        val multiplier = if (currencyUnit == CurrencyUnit.RIAL) 10L else 1L
        val unitLabel = currencyUnit.labelFa

        fun esc(value: String): String {
            val cleaned = value.replace("\r\n", " ").replace("\n", " ")
            return if (cleaned.contains(",") || cleaned.contains("\"")) {
                "\"${cleaned.replace("\"", "\"\"")}\""
            } else {
                cleaned
            }
        }

        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(
            listOf(
                "شناسه تراکنش",
                "تاریخ شمسی",
                "عنوان تراکنش",
                "شرح و منبع",
                "نوع تراکنش",
                "برچسب‌های سفارشی",
                "مبلغ کل ($unitLabel)",
                "پرداخت‌شده ($unitLabel)",
                "مانده ($unitLabel)",
                "وضعیت"
            ).joinToString(",")
        )

        report.filteredTransactions.forEach { item ->
            val tagNames = item.assignedTags.joinToString(" | ") { tag ->
                if (tag.englishHint.isNotBlank()) "${tag.nameFa} (${tag.englishHint})" else tag.nameFa
            }.ifBlank { "بدون برچسب" }

            sb.appendLine(
                listOf(
                    esc(item.transactionKey),
                    esc(item.dateJalali),
                    esc(item.titleFa),
                    esc(item.subtitleFa),
                    esc(item.sourceType.labelFa),
                    esc(tagNames),
                    (item.amountToman * multiplier).toString(),
                    (item.paidAmountToman * multiplier).toString(),
                    (item.remainingAmountToman * multiplier).toString(),
                    esc(if (item.isPaid) "تسویه‌شده" else "در جریان")
                ).joinToString(",")
            )
        }

        val activeTagsLabel = when {
            report.matchMode == TagFilterMatchMode.UNTAGGED_ONLY -> "فقط بدون برچسب"
            report.selectedTagIds.isEmpty() -> "همه برچسب‌ها"
            else -> report.allTags
                .filter { it.id in report.selectedTagIds }
                .joinToString(" + ") { it.nameFa }
        }
        sb.appendLine(
            listOf(
                "TAG_REPORT_SUMMARY",
                JalaliCalendarEngine.todayJalali(),
                esc("جمع کل گزارش فیلترشده (${report.filteredTransactions.size} تراکنش)"),
                esc(activeTagsLabel),
                esc(report.matchMode.labelFa),
                esc("${report.filteredShareOfAllSpendingPercent}% سهم از کل"),
                (report.filteredTotalSpendingToman * multiplier).toString(),
                (report.filteredPaidAmountToman * multiplier).toString(),
                (report.filteredRemainingAmountToman * multiplier).toString(),
                esc("ترازینو")
            ).joinToString(",")
        )

        return sb.toString()
    }

    private fun sanitizeField(raw: String): String {
        return raw.replace("|", " ").replace("\n", " ").replace("\r", " ").trim()
    }

    fun serializeState(state: TransactionCustomTagState): String {
        val sb = StringBuilder()
        state.tags.forEach { tag ->
            sb.appendLine(
                listOf(
                    "TAG",
                    sanitizeField(tag.id),
                    sanitizeField(tag.nameFa),
                    sanitizeField(tag.englishHint),
                    tag.colorHex.toString(),
                    tag.isPreset.toString()
                ).joinToString("|")
            )
        }
        state.assignments.forEach { (txKey, tagIds) ->
            val cleanKey = sanitizeField(txKey)
            val cleanIds = tagIds.map { sanitizeField(it) }.filter { it.isNotBlank() }.distinct()
            if (cleanKey.isNotBlank() && cleanIds.isNotEmpty()) {
                sb.appendLine("ASSIGN|$cleanKey|${cleanIds.joinToString(",")}")
            }
        }
        return sb.toString().trim()
    }

    fun deserializeState(raw: String?): TransactionCustomTagState {
        if (raw.isNullOrBlank()) return defaultState()
        return runCatching {
            val parsedTags = mutableListOf<TransactionLabelTag>()
            val rawAssignments = mutableMapOf<String, List<String>>()

            raw.lines().filter { it.isNotBlank() }.forEach { line ->
                val parts = line.split("|")
                when (parts.firstOrNull()) {
                    "TAG" -> if (parts.size >= 6) {
                        val id = parts[1].trim()
                        val nameFa = parts[2].trim()
                        if (id.isNotBlank() && nameFa.isNotBlank()) {
                            parsedTags += TransactionLabelTag(
                                id = id,
                                nameFa = nameFa,
                                englishHint = parts[3].trim(),
                                colorHex = parts[4].toLongOrNull() ?: 0xFF35B8AB,
                                isPreset = parts[5].toBooleanStrictOrNull() ?: false
                            )
                        }
                    }

                    "ASSIGN" -> if (parts.size >= 3) {
                        val txKey = parts[1].trim()
                        val ids = parts[2].split(",").map { it.trim() }.filter { it.isNotBlank() }
                        if (txKey.isNotBlank() && ids.isNotEmpty()) {
                            rawAssignments[txKey] = ids
                        }
                    }
                }
            }

            val mergedTags = LinkedHashMap<String, TransactionLabelTag>()
            defaultStarterTags().forEach { mergedTags[it.id] = it }
            parsedTags.forEach { mergedTags[it.id] = it }

            val validIds = mergedTags.keys
            val cleanAssignments = rawAssignments
                .mapValues { (_, ids) -> ids.filter { it in validIds }.distinct() }
                .filterValues { it.isNotEmpty() }

            TransactionCustomTagState(
                tags = mergedTags.values.toList(),
                assignments = cleanAssignments
            )
        }.getOrElse { defaultState() }
    }
}
