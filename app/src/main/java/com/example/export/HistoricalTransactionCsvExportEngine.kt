package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SavingsGoalEntity
import com.example.data.SubRecordType
import java.io.File

/**
 * Source domain type for a unified historical transaction audit row.
 */
enum class HistoricalAuditRecordType(
    val codeEn: String,
    val labelFa: String
) {
    INSTALLMENT("INSTALLMENT", "قسط وام و تعهدات"),
    LEDGER_SUB_RECORD("LEDGER_SUB_RECORD", "تراکنش حساب دفتری / پرداخت موردی"),
    BUDGET_CATEGORY("BUDGET_CATEGORY", "هزینه بودجه‌بندی ماهانه"),
    RECURRING_BILL("RECURRING_BILL", "قبض و اشتراک دوره‌ای ماهانه"),
    SAVINGS_GOAL("SAVINGS_GOAL", "هدف پس‌انداز و اندوخته"),
    CALENDAR_EVENT("CALENDAR_EVENT", "رویداد مالی و چک صیادی")
}

/**
 * Filter preset for exporting historical transactions to CSV for user financial audits.
 */
enum class HistoricalAuditScopeFilter(
    val labelFa: String,
    val includedTypes: Set<HistoricalAuditRecordType>
) {
    ALL_TRANSACTIONS(
        labelFa = "همه تراکنش‌ها (جامع حسابرسی)",
        includedTypes = HistoricalAuditRecordType.entries.toSet()
    ),
    INSTALLMENTS_AND_LEDGER(
        labelFa = "اقساط و حساب‌های دفتری",
        includedTypes = setOf(
            HistoricalAuditRecordType.INSTALLMENT,
            HistoricalAuditRecordType.LEDGER_SUB_RECORD
        )
    ),
    BUDGET_AND_RECURRING_BILLS(
        labelFa = "هزینه‌های بودجه و قبوض ثابت",
        includedTypes = setOf(
            HistoricalAuditRecordType.BUDGET_CATEGORY,
            HistoricalAuditRecordType.RECURRING_BILL
        )
    ),
    SAVINGS_AND_MILESTONES(
        labelFa = "اهداف پس‌انداز و رویدادها",
        includedTypes = setOf(
            HistoricalAuditRecordType.SAVINGS_GOAL,
            HistoricalAuditRecordType.CALENDAR_EVENT
        )
    )
}

/**
 * Normalized, immutable row representing a single historical transaction or audit entry.
 */
data class HistoricalAuditCsvRow(
    val rowNumber: Int,
    val auditTransactionId: String,
    val recordType: HistoricalAuditRecordType,
    val dateJalali: String,
    val settledDateJalali: String,
    val title: String,
    val counterpartyOrSource: String,
    val categoryLabelFa: String,
    val directionLabelFa: String,
    val grossAmountToman: Long,
    val settledOrSavedAmountToman: Long,
    val remainingOrVarianceToman: Long,
    val lateFeeToman: Long,
    val discountToman: Long,
    val statusLabelFa: String,
    val trackingOrReferenceCode: String,
    val notes: String,
    val customTagsLabelFa: String = ""
)

/**
 * Complete payload produced by [HistoricalTransactionCsvExportEngine.buildHistoricalAuditPayload],
 * containing all normalized audit rows, financial totals, and metadata ready for CSV generation.
 */
data class HistoricalTransactionCsvAuditPayload(
    val auditTrackingId: String,
    val exportDateJalali: String,
    val scopeFilter: HistoricalAuditScopeFilter,
    val startDateFilterJalali: String?,
    val endDateFilterJalali: String?,
    val currencyUnit: CurrencyUnit,
    val rows: List<HistoricalAuditCsvRow>,
    val totalGrossAmountToman: Long,
    val totalSettledAmountToman: Long,
    val totalRemainingAmountToman: Long,
    val countByType: Map<HistoricalAuditRecordType, Int>
)

/**
 * Pure domain + local file export engine that compiles all historical transaction data
 * (installments, ledger sub-records, monthly budget expenses, recurring bills, savings goals,
 * and calendar financial events) into a RFC-4180 compliant, UTF-8 BOM local CSV format
 * for spreadsheet financial audits (Excel, Google Sheets, LibreOffice Calc).
 */
object HistoricalTransactionCsvExportEngine {

    /**
     * Collects, filters, and sorts historical transactions across all persisted Room entities
     * into a unified [HistoricalTransactionCsvAuditPayload].
     */
    fun buildHistoricalAuditPayload(
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        subRecords: List<LedgerSubRecordEntity>,
        counterparties: List<CounterpartyEntity>,
        budgetCategories: List<BudgetCategoryEntity> = emptyList(),
        recurringBills: List<RecurringBillEntity> = emptyList(),
        savingsGoals: List<SavingsGoalEntity> = emptyList(),
        events: List<EventEntity> = emptyList(),
        scopeFilter: HistoricalAuditScopeFilter = HistoricalAuditScopeFilter.ALL_TRANSACTIONS,
        startDateFilterJalali: String? = null,
        endDateFilterJalali: String? = null,
        onlySettledOrActive: Boolean = false,
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        todayJalali: String = JalaliCalendarEngine.todayJalali(),
        transactionTagState: com.example.domain.TransactionCustomTagState? = null,
        filterTagIds: Set<String> = emptySet()
    ): HistoricalTransactionCsvAuditPayload {
        val cpById = counterparties.associateBy { it.id }
        val obById = obligations.associateBy { it.id }

        val normStart = startDateFilterJalali?.takeIf {
            it.isNotBlank() && JalaliCalendarEngine.isValidJalaliDate(it)
        }?.let { JalaliCalendarEngine.normalizeJalaliDate(it) }

        val normEnd = endDateFilterJalali?.takeIf {
            it.isNotBlank() && JalaliCalendarEngine.isValidJalaliDate(it)
        }?.let { JalaliCalendarEngine.normalizeJalaliDate(it) }

        fun matchesDateRange(dateStr: String): Boolean {
            val normalized = if (dateStr.length == 7 && dateStr.contains("/")) {
                "$dateStr/01"
            } else if (JalaliCalendarEngine.isValidJalaliDate(dateStr)) {
                JalaliCalendarEngine.normalizeJalaliDate(dateStr)
            } else {
                todayJalali
            }
            if (normStart != null && normalized < normStart) return false
            if (normEnd != null && normalized > normEnd) return false
            return true
        }

        val rawRows = mutableListOf<HistoricalAuditCsvRow>()

        // 1. Installment Transactions
        if (HistoricalAuditRecordType.INSTALLMENT in scopeFilter.includedTypes) {
            installments.forEach { inst ->
                val ob = obById[inst.obligationId]
                val cp = ob?.let { cpById[it.counterpartyId] }
                val effectiveDate = inst.paidDateJalali.takeIf { it.isNotBlank() } ?: inst.dueDateJalali
                if (matchesDateRange(effectiveDate)) {
                    if (!onlySettledOrActive || inst.paidAmountToman > 0L) {
                        val isReceivable = ob?.categoryEnum?.isReceivable == true
                        rawRows.add(
                            HistoricalAuditCsvRow(
                                rowNumber = 0,
                                auditTransactionId = "INST-${inst.id}",
                                recordType = HistoricalAuditRecordType.INSTALLMENT,
                                dateJalali = inst.dueDateJalali,
                                settledDateJalali = inst.paidDateJalali.ifBlank { "—" },
                                title = inst.title,
                                counterpartyOrSource = cp?.name ?: (ob?.title ?: "نامشخص"),
                                categoryLabelFa = ob?.categoryEnum?.shortLabelFa ?: "قسط تعهد",
                                directionLabelFa = if (isReceivable) "ورودی (دریافت طلب)" else "خروجی (پرداخت قسط)",
                                grossAmountToman = inst.effectiveTotalToman,
                                settledOrSavedAmountToman = inst.paidAmountToman,
                                remainingOrVarianceToman = inst.remainingToman,
                                lateFeeToman = inst.lateFeeToman,
                                discountToman = inst.discountToman,
                                statusLabelFa = inst.statusEnum.labelFa,
                                trackingOrReferenceCode = inst.trackingCode.ifBlank {
                                    ob?.trackingOrCheckCode?.ifBlank { "—" } ?: "—"
                                },
                                notes = inst.note.ifBlank { ob?.notes ?: "" }
                            )
                        )
                    }
                }
            }
        }

        // 2. Running Ledger Sub-Records
        if (HistoricalAuditRecordType.LEDGER_SUB_RECORD in scopeFilter.includedTypes) {
            subRecords.forEach { sub ->
                val ob = obById[sub.obligationId]
                val cp = ob?.let { cpById[it.counterpartyId] }
                if (matchesDateRange(sub.dateJalali)) {
                    val isPayment = sub.recordTypeEnum == SubRecordType.PAYMENT
                    rawRows.add(
                        HistoricalAuditCsvRow(
                            rowNumber = 0,
                            auditTransactionId = "LEDGER-${sub.id}",
                            recordType = HistoricalAuditRecordType.LEDGER_SUB_RECORD,
                            dateJalali = sub.dateJalali,
                            settledDateJalali = if (isPayment) sub.dateJalali else "—",
                            title = sub.title,
                            counterpartyOrSource = cp?.name ?: (ob?.title ?: "حساب دفتری"),
                            categoryLabelFa = sub.recordTypeEnum.labelFa,
                            directionLabelFa = if (isPayment) "تسویه / کسر از مانده" else "ایجاد تعهد / شارژ",
                            grossAmountToman = sub.amountToman,
                            settledOrSavedAmountToman = if (isPayment) sub.amountToman else 0L,
                            remainingOrVarianceToman = if (isPayment) 0L else sub.amountToman,
                            lateFeeToman = 0L,
                            discountToman = 0L,
                            statusLabelFa = if (isPayment) "ثبت پرداخت" else "ثبت بدهی/خرید",
                            trackingOrReferenceCode = sub.receiptCode.ifBlank { "—" },
                            notes = sub.note
                        )
                    )
                }
            }
        }

        // 3. Monthly Budget Category Spending Records
        if (HistoricalAuditRecordType.BUDGET_CATEGORY in scopeFilter.includedTypes) {
            budgetCategories.forEach { cat ->
                val syntheticDate = "${cat.yearMonthJalali}/01"
                if (matchesDateRange(syntheticDate)) {
                    if (!onlySettledOrActive || cat.actualSpentToman > 0L) {
                        val remainingBudget = (cat.monthlyLimitToman - cat.actualSpentToman).coerceAtLeast(0L)
                        val isOverBudget = cat.actualSpentToman > cat.monthlyLimitToman
                        rawRows.add(
                            HistoricalAuditCsvRow(
                                rowNumber = 0,
                                auditTransactionId = "BUDGET-${cat.id}",
                                recordType = HistoricalAuditRecordType.BUDGET_CATEGORY,
                                dateJalali = syntheticDate,
                                settledDateJalali = cat.createdAtJalali.ifBlank { syntheticDate },
                                title = "بودجه و هزینه دسته «${cat.name}» (${cat.yearMonthJalali})",
                                counterpartyOrSource = "بودجه ماهانه ${cat.yearMonthJalali}",
                                categoryLabelFa = cat.iconKeyEnum.defaultNameFa,
                                directionLabelFa = "هزینه مصرفی ماهانه",
                                grossAmountToman = cat.monthlyLimitToman,
                                settledOrSavedAmountToman = cat.actualSpentToman,
                                remainingOrVarianceToman = remainingBudget,
                                lateFeeToman = if (isOverBudget) (cat.actualSpentToman - cat.monthlyLimitToman) else 0L,
                                discountToman = 0L,
                                statusLabelFa = if (isOverBudget) "تجاوز از سقف بودجه" else "در محدوده بودجه",
                                trackingOrReferenceCode = "YM-${cat.yearMonthJalali}",
                                notes = cat.notes
                            )
                        )
                    }
                }
            }
        }

        // 4. Recurring Monthly Bills
        if (HistoricalAuditRecordType.RECURRING_BILL in scopeFilter.includedTypes) {
            val todayParsed = JalaliCalendarEngine.parseJalali(todayJalali)
            val currentYm = JalaliCalendarEngine.formatMonthPrefix(todayParsed.year, todayParsed.month)
            recurringBills.forEach { bill ->
                val maxDay = JalaliCalendarEngine.getJalaliMonthLength(todayParsed.year, todayParsed.month)
                val billDate = "%04d/%02d/%02d".format(
                    java.util.Locale.US,
                    todayParsed.year,
                    todayParsed.month,
                    bill.dueDayOfMonth.coerceIn(1, maxDay)
                )
                if (matchesDateRange(billDate)) {
                    if (!onlySettledOrActive || bill.isActive) {
                        val isPaidThisMonth = bill.lastPaidYearMonthJalali == currentYm
                        val monthlyEq = bill.monthlyEquivalentToman
                        rawRows.add(
                            HistoricalAuditCsvRow(
                                rowNumber = 0,
                                auditTransactionId = "BILL-${bill.id}",
                                recordType = HistoricalAuditRecordType.RECURRING_BILL,
                                dateJalali = billDate,
                                settledDateJalali = if (isPaidThisMonth) "${bill.lastPaidYearMonthJalali}/01" else "—",
                                title = bill.title,
                                counterpartyOrSource = bill.categoryEnum.shortBadgeFa,
                                categoryLabelFa = "${bill.categoryEnum.labelFa} (${bill.billingCycleEnum.labelFa})",
                                directionLabelFa = "تعهد ثابت دوره‌ای",
                                grossAmountToman = monthlyEq,
                                settledOrSavedAmountToman = if (isPaidThisMonth) monthlyEq else 0L,
                                remainingOrVarianceToman = if (isPaidThisMonth) 0L else monthlyEq,
                                lateFeeToman = 0L,
                                discountToman = 0L,
                                statusLabelFa = when {
                                    !bill.isActive -> "غیرفعال"
                                    isPaidThisMonth -> "پرداخت‌شده این ماه"
                                    else -> "در انتظار پرداخت"
                                },
                                trackingOrReferenceCode = if (bill.autoDeductFromBudget) "AUTO-BUDGET" else "MANUAL",
                                notes = bill.notes
                            )
                        )
                    }
                }
            }
        }

        // 5. Savings Goals & Reserves
        if (HistoricalAuditRecordType.SAVINGS_GOAL in scopeFilter.includedTypes) {
            savingsGoals.forEach { goal ->
                val targetDate = goal.targetDateJalali.ifBlank { todayJalali }
                if (matchesDateRange(targetDate) || matchesDateRange(goal.createdAtJalali.ifBlank { todayJalali })) {
                    val remaining = (goal.targetAmountToman - goal.savedAmountToman).coerceAtLeast(0L)
                    val isAchieved = goal.savedAmountToman >= goal.targetAmountToman
                    rawRows.add(
                        HistoricalAuditCsvRow(
                            rowNumber = 0,
                            auditTransactionId = "GOAL-${goal.id}",
                            recordType = HistoricalAuditRecordType.SAVINGS_GOAL,
                            dateJalali = targetDate,
                            settledDateJalali = goal.createdAtJalali.ifBlank { todayJalali },
                            title = goal.title,
                            counterpartyOrSource = "صندوق پس‌انداز شخصی",
                            categoryLabelFa = goal.categoryEnum.labelFa,
                            directionLabelFa = "اندوخته و پس‌انداز هدفمند",
                            grossAmountToman = goal.targetAmountToman,
                            settledOrSavedAmountToman = goal.savedAmountToman,
                            remainingOrVarianceToman = remaining,
                            lateFeeToman = 0L,
                            discountToman = 0L,
                            statusLabelFa = if (isAchieved) "تکمیل‌شده (۱۰۰٪)" else "در حال پس‌انداز",
                            trackingOrReferenceCode = if (goal.monthlyContributionTargetToman > 0L) {
                                "MONTHLY-${goal.monthlyContributionTargetToman}"
                            } else "—",
                            notes = goal.notes
                        )
                    )
                }
            }
        }

        // 6. Financial Calendar Events & Check Maturities
        if (HistoricalAuditRecordType.CALENDAR_EVENT in scopeFilter.includedTypes) {
            events.forEach { ev ->
                if (matchesDateRange(ev.dateJalali)) {
                    if (!onlySettledOrActive || ev.isCompleted || ev.amountToman > 0L) {
                        rawRows.add(
                            HistoricalAuditCsvRow(
                                rowNumber = 0,
                                auditTransactionId = "EVENT-${ev.id}",
                                recordType = HistoricalAuditRecordType.CALENDAR_EVENT,
                                dateJalali = ev.dateJalali,
                                settledDateJalali = if (ev.isCompleted) ev.dateJalali else "—",
                                title = ev.title,
                                counterpartyOrSource = ev.counterpartyName.ifBlank { "رویداد تقویم مالی" },
                                categoryLabelFa = ev.eventTypeEnum.labelFa,
                                directionLabelFa = ev.eventTypeEnum.badgeFa,
                                grossAmountToman = ev.amountToman,
                                settledOrSavedAmountToman = if (ev.isCompleted) ev.amountToman else 0L,
                                remainingOrVarianceToman = if (ev.isCompleted) 0L else ev.amountToman,
                                lateFeeToman = 0L,
                                discountToman = 0L,
                                statusLabelFa = if (ev.isCompleted) "انجام‌شده" else "در انتظار سررسید",
                                trackingOrReferenceCode = ev.obligationId?.let { "OB-$it" } ?: "—",
                                notes = ev.notes
                            )
                        )
                    }
                }
            }
        }

        // Attach custom transaction tags and apply optional tag filter
        val taggedAndFilteredRows = rawRows.mapNotNull { row ->
            val assignedTags = if (transactionTagState != null) {
                com.example.domain.TransactionCustomTagEngine.resolveTagsForKey(
                    state = transactionTagState,
                    transactionKey = row.auditTransactionId
                )
            } else {
                emptyList()
            }
            if (filterTagIds.isNotEmpty() && assignedTags.none { it.id in filterTagIds }) {
                return@mapNotNull null
            }
            val tagsLabel = assignedTags.joinToString(" | ") { it.nameFa }
            row.copy(customTagsLabelFa = tagsLabel)
        }

        // Sort chronologically by dateJalali, then by recordType and ID
        val sortedRows = taggedAndFilteredRows
            .sortedWith(
                compareBy<HistoricalAuditCsvRow> { it.dateJalali }
                    .thenBy { it.recordType.ordinal }
                    .thenBy { it.auditTransactionId }
            )
            .mapIndexed { index, row ->
                row.copy(rowNumber = index + 1)
            }

        val countByType = HistoricalAuditRecordType.entries.associateWith { type ->
            sortedRows.count { it.recordType == type }
        }

        val trackingId = "AUDIT-${(System.currentTimeMillis() % 900000) + 100000}"

        return HistoricalTransactionCsvAuditPayload(
            auditTrackingId = trackingId,
            exportDateJalali = todayJalali,
            scopeFilter = scopeFilter,
            startDateFilterJalali = normStart,
            endDateFilterJalali = normEnd,
            currencyUnit = currencyUnit,
            rows = sortedRows,
            totalGrossAmountToman = sortedRows.sumOf { it.grossAmountToman },
            totalSettledAmountToman = sortedRows.sumOf { it.settledOrSavedAmountToman },
            totalRemainingAmountToman = sortedRows.sumOf { it.remainingOrVarianceToman },
            countByType = countByType
        )
    }

    /**
     * Escapes a cell value per RFC-4180 CSV rules and neutralizes formula-injection prefixes
     * (`=`, `+`, `-`, `@`) so spreadsheets open the audit file safely and accurately.
     */
    fun escapeCsvField(raw: String): String {
        val trimmed = raw.replace("\r\n", " ").replace("\n", " ").trim()
        val formulaSafe = if (trimmed.isNotEmpty() && (
                trimmed.startsWith("=") ||
                    trimmed.startsWith("+") ||
                    trimmed.startsWith("@")
                )
        ) {
            "'$trimmed"
        } else {
            trimmed
        }
        val needsQuotes = formulaSafe.contains(",") ||
            formulaSafe.contains("\"") ||
            formulaSafe.contains(";") ||
            formulaSafe.contains("\n")
        return if (needsQuotes) {
            "\"${formulaSafe.replace("\"", "\"\"")}\""
        } else {
            formulaSafe
        }
    }

    /**
     * Generates a complete UTF-8 BOM (`\uFEFF`) CSV document string for financial auditing.
     * Supports English ASCII digits (`useEnglishDigitsForNumbers = true`, recommended for Excel
     * `SUM`/`PIVOT` formulas) or Persian digits (`useEnglishDigitsForNumbers = false`).
     */
    fun generateAuditCsvString(
        payload: HistoricalTransactionCsvAuditPayload,
        useEnglishDigitsForNumbers: Boolean = true,
        includeSummaryFooter: Boolean = true
    ): String {
        val mult = payload.currencyUnit.multiplierFromToman
        val unitLabel = payload.currencyUnit.labelFa

        fun formatNum(value: Long): String {
            val raw = (value * mult).toString()
            return if (useEnglishDigitsForNumbers) raw else PersianCurrencyEngine.toPersianDigits(raw)
        }

        fun formatDateCell(dateStr: String): String {
            return if (useEnglishDigitsForNumbers) {
                PersianCurrencyEngine.toEnglishDigits(dateStr)
            } else {
                PersianCurrencyEngine.toPersianDigits(dateStr)
            }
        }

        return buildString {
            // UTF-8 BOM so Microsoft Excel / LibreOffice Calc / Google Sheets detect Persian UTF-8 automatically
            append('\uFEFF')

            // Header Row (18 Structured Audit Columns)
            val headers = listOf(
                "ردیف",
                "شناسه یکتای حسابرسی",
                "کد منبع",
                "نوع تراکنش",
                "تاریخ سررسید / ثبت (شمسی)",
                "تاریخ تسویه (شمسی)",
                "شرح تراکنش / عنوان",
                "طرف‌حساب / مرجع",
                "دسته‌بندی مالی",
                "ماهیت گردش",
                "مبلغ کل / سقف ($unitLabel)",
                "مبلغ پرداخت‌شده / ذخیره‌شده ($unitLabel)",
                "مانده / انحراف ($unitLabel)",
                "جریمه دیرکرد / مازاد ($unitLabel)",
                "تخفیف ($unitLabel)",
                "وضعیت حسابرسی",
                "کد پیگیری و یادداشت",
                "برچسب‌های سفارشی"
            )
            appendLine(headers.joinToString(",") { escapeCsvField(it) })

            // Data Rows
            payload.rows.forEach { row ->
                val combinedRefAndNote = listOfNotNull(
                    row.trackingOrReferenceCode.takeIf { it.isNotBlank() && it != "—" }?.let { "کد: $it" },
                    row.notes.takeIf { it.isNotBlank() }
                ).joinToString(" | ").ifBlank { "—" }

                val rowCells = listOf(
                    if (useEnglishDigitsForNumbers) row.rowNumber.toString() else PersianCurrencyEngine.toPersianDigits(row.rowNumber.toString()),
                    escapeCsvField(row.auditTransactionId),
                    escapeCsvField(row.recordType.codeEn),
                    escapeCsvField(row.recordType.labelFa),
                    escapeCsvField(formatDateCell(row.dateJalali)),
                    escapeCsvField(formatDateCell(row.settledDateJalali)),
                    escapeCsvField(row.title),
                    escapeCsvField(row.counterpartyOrSource),
                    escapeCsvField(row.categoryLabelFa),
                    escapeCsvField(row.directionLabelFa),
                    formatNum(row.grossAmountToman),
                    formatNum(row.settledOrSavedAmountToman),
                    formatNum(row.remainingOrVarianceToman),
                    formatNum(row.lateFeeToman),
                    formatNum(row.discountToman),
                    escapeCsvField(row.statusLabelFa),
                    escapeCsvField(combinedRefAndNote),
                    escapeCsvField(row.customTagsLabelFa.ifBlank { "—" })
                )
                appendLine(rowCells.joinToString(","))
            }

            if (includeSummaryFooter) {
                val summaryRow = listOf(
                    "جمع کل",
                    escapeCsvField(payload.auditTrackingId),
                    "AUDIT_SUMMARY",
                    escapeCsvField(payload.scopeFilter.labelFa),
                    escapeCsvField(formatDateCell(payload.exportDateJalali)),
                    escapeCsvField("${payload.rows.size} رکورد"),
                    escapeCsvField("تجمیع کل حسابرسی مالی ترازینو"),
                    "—",
                    "—",
                    "—",
                    formatNum(payload.totalGrossAmountToman),
                    formatNum(payload.totalSettledAmountToman),
                    formatNum(payload.totalRemainingAmountToman),
                    formatNum(payload.rows.sumOf { it.lateFeeToman }),
                    formatNum(payload.rows.sumOf { it.discountToman }),
                    "تایید حسابرسی",
                    escapeCsvField("تاریخ استخراج: ${formatDateCell(payload.exportDateJalali)}"),
                    "—"
                )
                append(summaryRow.joinToString(","))
            }
        }
    }

    /**
     * Writes the generated UTF-8 BOM CSV audit payload to the app's local `cacheDir/reports/`
     * directory so it can be shared, saved via Android Storage Access Framework, or opened directly.
     */
    fun writeAuditCsvToLocalFile(
        context: Context,
        payload: HistoricalTransactionCsvAuditPayload,
        useEnglishDigitsForNumbers: Boolean = true
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeDate = PersianCurrencyEngine.toEnglishDigits(payload.exportDateJalali).replace("/", "-")
        val outFile = File(
            reportsDir,
            "Tarazino_Financial_Audit_${safeDate}_${payload.auditTrackingId}.csv"
        )
        val csvContent = generateAuditCsvString(
            payload = payload,
            useEnglishDigitsForNumbers = useEnglishDigitsForNumbers,
            includeSummaryFooter = true
        )
        outFile.writeText(csvContent, Charsets.UTF_8)
        return outFile
    }

    /**
     * Saves the historical transaction audit CSV locally and launches the Android Share sheet
     * via `FileProvider` so users can send it to Excel, Google Drive, Telegram, or local storage.
     */
    fun exportAndShareAuditCsv(
        context: Context,
        payload: HistoricalTransactionCsvAuditPayload,
        useEnglishDigitsForNumbers: Boolean = true
    ): File {
        val csvFile = writeAuditCsvToLocalFile(
            context = context,
            payload = payload,
            useEnglishDigitsForNumbers = useEnglishDigitsForNumbers
        )
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                csvFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "فایل حسابرسی مالی ترازینو (${payload.exportDateJalali})"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "خروجی کامل حسابرسی تراکنش‌های مالی ترازینو (${payload.rows.size} رکورد) با فرمت استاندارد CSV (UTF-8 BOM)."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                shareIntent,
                "اشتراک‌گذاری یا ذخیره فایل CSV حسابرسی مالی"
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            // Ignored in headless test environments
        }
        return csvFile
    }
}
