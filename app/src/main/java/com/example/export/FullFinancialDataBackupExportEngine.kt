package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.DebtPayoffGoalEntity
import com.example.data.EventEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.ObligationEntity
import com.example.data.RecurringBillEntity
import com.example.data.SavingsGoalEntity
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Supported user-backup export formats for all financial data and payment schedules.
 */
enum class BackupExportFormat(
    val labelFa: String,
    val shortBadgeFa: String,
    val extension: String,
    val mimeType: String
) {
    JSON(
        labelFa = "پشتیبان کامل JSON",
        shortBadgeFa = "JSON",
        extension = "json",
        mimeType = "application/json"
    ),
    CSV_ALL_DATA(
        labelFa = "همه داده‌ها + اقساط (CSV)",
        shortBadgeFa = "CSV کامل",
        extension = "csv",
        mimeType = "text/csv"
    ),
    CSV_PAYMENT_SCHEDULES(
        labelFa = "جدول برنامه اقساط (CSV)",
        shortBadgeFa = "CSV اقساط",
        extension = "csv",
        mimeType = "text/csv"
    )
}

/**
 * Immutable snapshot of every financial table and payment schedule in the local vault.
 */
data class FinancialBackupSnapshot(
    val counterparties: List<CounterpartyEntity>,
    val obligations: List<ObligationEntity>,
    val installments: List<InstallmentEntity>,
    val subRecords: List<LedgerSubRecordEntity>,
    val budgetCategories: List<BudgetCategoryEntity>,
    val savingsGoals: List<SavingsGoalEntity>,
    val debtPayoffGoals: List<DebtPayoffGoalEntity>,
    val recurringBills: List<RecurringBillEntity>,
    val events: List<EventEntity>,
    val currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
    val exportedAtJalali: String = JalaliCalendarEngine.todayJalali()
)

data class FinancialBackupExportStats(
    val counterpartiesCount: Int,
    val obligationsCount: Int,
    val paymentScheduleRowsCount: Int,
    val ledgerSubRecordsCount: Int,
    val budgetCategoriesCount: Int,
    val savingsGoalsCount: Int,
    val debtPayoffGoalsCount: Int,
    val recurringBillsCount: Int,
    val eventsCount: Int,
    val totalRecordsCount: Int
)

data class FinancialBackupArtifact(
    val format: BackupExportFormat,
    val fileName: String,
    val mimeType: String,
    val content: String,
    val recordCount: Int,
    val byteSize: Int
)

/**
 * Pure-JVM engine that serializes all financial records and complete payment schedules
 * into RFC 8259 JSON or Excel-ready UTF-8 BOM RFC 4180 CSV files, paired with zero-permission
 * Android Storage Access Framework (SAF) & FileProvider sharing utilities.
 */
object FullFinancialDataBackupExportEngine {

    const val BACKUP_SCHEMA_VERSION = 6
    private const val UTF8_BOM = "\uFEFF"

    fun computeStats(snapshot: FinancialBackupSnapshot): FinancialBackupExportStats {
        val total = snapshot.counterparties.size +
            snapshot.obligations.size +
            snapshot.installments.size +
            snapshot.subRecords.size +
            snapshot.budgetCategories.size +
            snapshot.savingsGoals.size +
            snapshot.debtPayoffGoals.size +
            snapshot.recurringBills.size +
            snapshot.events.size
        return FinancialBackupExportStats(
            counterpartiesCount = snapshot.counterparties.size,
            obligationsCount = snapshot.obligations.size,
            paymentScheduleRowsCount = snapshot.installments.size,
            ledgerSubRecordsCount = snapshot.subRecords.size,
            budgetCategoriesCount = snapshot.budgetCategories.size,
            savingsGoalsCount = snapshot.savingsGoals.size,
            debtPayoffGoalsCount = snapshot.debtPayoffGoals.size,
            recurringBillsCount = snapshot.recurringBills.size,
            eventsCount = snapshot.events.size,
            totalRecordsCount = total
        )
    }

    fun buildSuggestedFileName(
        format: BackupExportFormat,
        exportedAtJalali: String = JalaliCalendarEngine.todayJalali()
    ): String {
        val safeDate = exportedAtJalali.replace('/', '-').replace(' ', '_')
        val prefix = when (format) {
            BackupExportFormat.JSON -> "tarazino_financial_backup"
            BackupExportFormat.CSV_ALL_DATA -> "tarazino_full_financial_backup"
            BackupExportFormat.CSV_PAYMENT_SCHEDULES -> "tarazino_payment_schedules"
        }
        return "${prefix}_$safeDate.${format.extension}"
    }

    fun buildArtifact(
        snapshot: FinancialBackupSnapshot,
        format: BackupExportFormat
    ): FinancialBackupArtifact {
        val stats = computeStats(snapshot)
        val content = when (format) {
            BackupExportFormat.JSON -> buildJsonBackup(snapshot)
            BackupExportFormat.CSV_ALL_DATA -> buildUnifiedCsvBackup(snapshot)
            BackupExportFormat.CSV_PAYMENT_SCHEDULES -> buildPaymentSchedulesCsv(snapshot)
        }
        val records = if (format == BackupExportFormat.CSV_PAYMENT_SCHEDULES) {
            stats.paymentScheduleRowsCount
        } else {
            stats.totalRecordsCount
        }
        return FinancialBackupArtifact(
            format = format,
            fileName = buildSuggestedFileName(format, snapshot.exportedAtJalali),
            mimeType = format.mimeType,
            content = content,
            recordCount = records,
            byteSize = content.toByteArray(StandardCharsets.UTF_8).size
        )
    }

    fun buildJsonBackup(snapshot: FinancialBackupSnapshot): String {
        val stats = computeStats(snapshot)
        val cpById = snapshot.counterparties.associateBy { it.id }
        val obById = snapshot.obligations.associateBy { it.id }
        val totalRemainingDebt = snapshot.installments
            .filter { inst ->
                val ob = obById[inst.obligationId]
                ob != null && !ob.categoryEnum.isReceivable && inst.status != InstallmentStatus.PAID.name
            }
            .sumOf { it.remainingToman }

        return buildString(capacity = 4096) {
            appendLine("{")
            appendLine("  \"schemaVersion\": $BACKUP_SCHEMA_VERSION,")
            appendLine("  \"appName\": \"Tarazino\",")
            appendLine("  \"exportedAtJalali\": ${jsonStr(snapshot.exportedAtJalali)},")
            appendLine("  \"currencyUnit\": ${jsonStr(snapshot.currencyUnit.name)},")
            appendLine("  \"summary\": {")
            appendLine("    \"totalRecords\": ${stats.totalRecordsCount},")
            appendLine("    \"counterpartiesCount\": ${stats.counterpartiesCount},")
            appendLine("    \"obligationsCount\": ${stats.obligationsCount},")
            appendLine("    \"paymentSchedulesCount\": ${stats.paymentScheduleRowsCount},")
            appendLine("    \"ledgerSubRecordsCount\": ${stats.ledgerSubRecordsCount},")
            appendLine("    \"budgetCategoriesCount\": ${stats.budgetCategoriesCount},")
            appendLine("    \"savingsGoalsCount\": ${stats.savingsGoalsCount},")
            appendLine("    \"debtPayoffGoalsCount\": ${stats.debtPayoffGoalsCount},")
            appendLine("    \"recurringBillsCount\": ${stats.recurringBillsCount},")
            appendLine("    \"eventsCount\": ${stats.eventsCount},")
            appendLine("    \"totalRemainingScheduledDebtToman\": $totalRemainingDebt")
            appendLine("  },")

            // 1. Counterparties
            appendJsonArray("counterparties", snapshot.counterparties, trailingComma = true) { cp ->
                """{"id":${cp.id},"name":${jsonStr(cp.name)},"category":${jsonStr(cp.category)},"trustPriority":${jsonStr(cp.trustPriority)},"cardNumber":${jsonStr(cp.cardNumber)},"shebaNumber":${jsonStr(cp.shebaNumber)},"phoneNumber":${jsonStr(cp.phoneNumber)},"description":${jsonStr(cp.description)},"createdAtJalali":${jsonStr(cp.createdAtJalali)}}"""
            }

            // 2. Obligations
            appendJsonArray("obligations", snapshot.obligations, trailingComma = true) { ob ->
                val cpName = cpById[ob.counterpartyId]?.name.orEmpty()
                """{"id":${ob.id},"counterpartyId":${ob.counterpartyId},"counterpartyName":${jsonStr(cpName)},"title":${jsonStr(ob.title)},"category":${jsonStr(ob.category)},"scheduleMode":${jsonStr(ob.scheduleMode)},"principalAmountToman":${ob.principalAmountToman},"profitOrFeeToman":${ob.profitOrFeeToman},"downPaymentToman":${ob.downPaymentToman},"netPayableToman":${ob.netPayableToman},"installmentCount":${ob.installmentCount},"paymentInterval":${jsonStr(ob.paymentInterval)},"firstDueDateJalali":${jsonStr(ob.firstDueDateJalali)},"trustPriority":${jsonStr(ob.trustPriority)},"trackingOrCheckCode":${jsonStr(ob.trackingOrCheckCode)},"notes":${jsonStr(ob.notes)},"createdAtJalali":${jsonStr(ob.createdAtJalali)}}"""
            }

            // 3. Payment Schedules (Installments)
            appendJsonArray("paymentSchedules", snapshot.installments, trailingComma = true) { inst ->
                val ob = obById[inst.obligationId]
                val cpName = ob?.let { cpById[it.counterpartyId]?.name }.orEmpty()
                """{"id":${inst.id},"obligationId":${inst.obligationId},"obligationTitle":${jsonStr(ob?.title.orEmpty())},"counterpartyName":${jsonStr(cpName)},"installmentNumber":${inst.installmentNumber},"title":${jsonStr(inst.title)},"dueDateJalali":${jsonStr(inst.dueDateJalali)},"amountToman":${inst.amountToman},"paidAmountToman":${inst.paidAmountToman},"lateFeeToman":${inst.lateFeeToman},"discountToman":${inst.discountToman},"remainingToman":${inst.remainingToman},"status":${jsonStr(inst.status)},"paidDateJalali":${jsonStr(inst.paidDateJalali)},"snoozedUntilJalali":${jsonStr(inst.snoozedUntilJalali)},"trackingCode":${jsonStr(inst.trackingCode)},"note":${jsonStr(inst.note)}}"""
            }

            // 4. Ledger Sub-Records
            appendJsonArray("ledgerSubRecords", snapshot.subRecords, trailingComma = true) { sub ->
                """{"id":${sub.id},"obligationId":${sub.obligationId},"title":${jsonStr(sub.title)},"dateJalali":${jsonStr(sub.dateJalali)},"amountToman":${sub.amountToman},"recordType":${jsonStr(sub.recordType)},"receiptCode":${jsonStr(sub.receiptCode)},"note":${jsonStr(sub.note)}}"""
            }

            // 5. Budget Categories
            appendJsonArray("budgetCategories", snapshot.budgetCategories, trailingComma = true) { b ->
                """{"id":${b.id},"name":${jsonStr(b.name)},"iconKey":${jsonStr(b.iconKey)},"yearMonthJalali":${jsonStr(b.yearMonthJalali)},"monthlyLimitToman":${b.monthlyLimitToman},"actualSpentToman":${b.actualSpentToman},"notes":${jsonStr(b.notes)},"createdAtJalali":${jsonStr(b.createdAtJalali)}}"""
            }

            // 6. Savings Goals
            appendJsonArray("savingsGoals", snapshot.savingsGoals, trailingComma = true) { g ->
                """{"id":${g.id},"title":${jsonStr(g.title)},"category":${jsonStr(g.category)},"targetAmountToman":${g.targetAmountToman},"savedAmountToman":${g.savedAmountToman},"monthlyContributionTargetToman":${g.monthlyContributionTargetToman},"targetDateJalali":${jsonStr(g.targetDateJalali)},"linkedBudgetCategoryId":${g.linkedBudgetCategoryId ?: "null"},"notes":${jsonStr(g.notes)},"createdAtJalali":${jsonStr(g.createdAtJalali)}}"""
            }

            // 7. Debt Payoff Goals
            appendJsonArray("debtPayoffGoals", snapshot.debtPayoffGoals, trailingComma = true) { dg ->
                val obTitle = obById[dg.obligationId]?.title.orEmpty()
                """{"id":${dg.id},"obligationId":${dg.obligationId},"obligationTitle":${jsonStr(obTitle)},"targetPayoffDateJalali":${jsonStr(dg.targetPayoffDateJalali)},"monthlyCommitmentToman":${dg.monthlyCommitmentToman},"note":${jsonStr(dg.note)},"createdAtJalali":${jsonStr(dg.createdAtJalali)},"updatedAtJalali":${jsonStr(dg.updatedAtJalali)}}"""
            }

            // 8. Recurring Bills
            appendJsonArray("recurringBills", snapshot.recurringBills, trailingComma = true) { rb ->
                """{"id":${rb.id},"title":${jsonStr(rb.title)},"category":${jsonStr(rb.category)},"amountToman":${rb.amountToman},"billingCycle":${jsonStr(rb.billingCycle)},"dueDayOfMonth":${rb.dueDayOfMonth},"isActive":${rb.isActive},"autoDeductFromBudget":${rb.autoDeductFromBudget},"lastPaidYearMonthJalali":${jsonStr(rb.lastPaidYearMonthJalali)},"notes":${jsonStr(rb.notes)},"createdAtJalali":${jsonStr(rb.createdAtJalali)}}"""
            }

            // 9. Financial Calendar Events
            appendJsonArray("events", snapshot.events, trailingComma = false) { ev ->
                """{"id":${ev.id},"title":${jsonStr(ev.title)},"eventType":${jsonStr(ev.eventType)},"dateJalali":${jsonStr(ev.dateJalali)},"amountToman":${ev.amountToman},"isCompleted":${ev.isCompleted},"obligationId":${ev.obligationId ?: "null"},"installmentId":${ev.installmentId ?: "null"},"counterpartyName":${jsonStr(ev.counterpartyName)},"notes":${jsonStr(ev.notes)},"createdAtJalali":${jsonStr(ev.createdAtJalali)}}"""
            }

            append("}")
        }
    }

    fun buildPaymentSchedulesCsv(snapshot: FinancialBackupSnapshot): String {
        val cpById = snapshot.counterparties.associateBy { it.id }
        val obById = snapshot.obligations.associateBy { it.id }

        return buildString(capacity = 2048) {
            append(UTF8_BOM)
            appendCsvRow(
                "InstallmentId",
                "ObligationId",
                "ObligationTitle",
                "Counterparty",
                "Category",
                "InstallmentNumber",
                "DueDateJalali",
                "AmountDueToman",
                "PaidAmountToman",
                "LateFeeToman",
                "DiscountToman",
                "RemainingToman",
                "Status",
                "PaidDateJalali",
                "SnoozedUntilJalali",
                "TrackingCode",
                "Note"
            )
            snapshot.installments
                .sortedWith(compareBy<InstallmentEntity> { it.dueDateJalali }.thenBy { it.obligationId }.thenBy { it.installmentNumber })
                .forEach { inst ->
                    val ob = obById[inst.obligationId]
                    val cpName = ob?.let { cpById[it.counterpartyId]?.name }.orEmpty()
                    appendCsvRow(
                        inst.id.toString(),
                        inst.obligationId.toString(),
                        ob?.title ?: inst.title,
                        cpName,
                        ob?.categoryEnum?.shortLabelFa.orEmpty(),
                        inst.installmentNumber.toString(),
                        inst.dueDateJalali,
                        inst.amountToman.toString(),
                        inst.paidAmountToman.toString(),
                        inst.lateFeeToman.toString(),
                        inst.discountToman.toString(),
                        inst.remainingToman.toString(),
                        inst.status,
                        inst.paidDateJalali,
                        inst.snoozedUntilJalali,
                        inst.trackingCode,
                        inst.note
                    )
                }
        }
    }

    fun buildUnifiedCsvBackup(snapshot: FinancialBackupSnapshot): String {
        val cpById = snapshot.counterparties.associateBy { it.id }
        val obById = snapshot.obligations.associateBy { it.id }

        return buildString(capacity = 4096) {
            append(UTF8_BOM)
            appendCsvRow(
                "RecordType",
                "Id",
                "ParentId",
                "Title",
                "Counterparty",
                "Category",
                "DateJalali",
                "AmountToman",
                "PaidOrSavedToman",
                "RemainingToman",
                "Status",
                "Notes"
            )

            snapshot.counterparties.forEach { cp ->
                appendCsvRow(
                    "COUNTERPARTY", cp.id.toString(), "", cp.name, cp.name,
                    cp.category, cp.createdAtJalali, "0", "0", "0", cp.trustPriority, cp.description
                )
            }

            snapshot.obligations.forEach { ob ->
                val cpName = cpById[ob.counterpartyId]?.name.orEmpty()
                appendCsvRow(
                    "OBLIGATION", ob.id.toString(), ob.counterpartyId.toString(), ob.title, cpName,
                    ob.category, ob.firstDueDateJalali, ob.netPayableToman.toString(), ob.downPaymentToman.toString(),
                    ob.netPayableToman.toString(), ob.scheduleMode, ob.notes
                )
            }

            snapshot.installments.sortedBy { it.dueDateJalali }.forEach { inst ->
                val ob = obById[inst.obligationId]
                val cpName = ob?.let { cpById[it.counterpartyId]?.name }.orEmpty()
                appendCsvRow(
                    "PAYMENT_SCHEDULE", inst.id.toString(), inst.obligationId.toString(),
                    "${ob?.title ?: inst.title} (#${inst.installmentNumber})", cpName,
                    ob?.category.orEmpty(), inst.dueDateJalali, inst.effectiveTotalToman.toString(),
                    inst.paidAmountToman.toString(), inst.remainingToman.toString(), inst.status, inst.note
                )
            }

            snapshot.subRecords.forEach { sub ->
                val ob = obById[sub.obligationId]
                appendCsvRow(
                    "LEDGER_SUB_RECORD", sub.id.toString(), sub.obligationId.toString(),
                    sub.title, ob?.title.orEmpty(), sub.recordType, sub.dateJalali,
                    sub.amountToman.toString(), "0", "0", sub.receiptCode, sub.note
                )
            }

            snapshot.budgetCategories.forEach { b ->
                val rem = (b.monthlyLimitToman - b.actualSpentToman).coerceAtLeast(0L)
                appendCsvRow(
                    "BUDGET_CATEGORY", b.id.toString(), "", b.name, "", b.iconKey,
                    b.yearMonthJalali, b.monthlyLimitToman.toString(), b.actualSpentToman.toString(),
                    rem.toString(), "ACTIVE", b.notes
                )
            }

            snapshot.savingsGoals.forEach { g ->
                val rem = (g.targetAmountToman - g.savedAmountToman).coerceAtLeast(0L)
                appendCsvRow(
                    "SAVINGS_GOAL", g.id.toString(), g.linkedBudgetCategoryId?.toString().orEmpty(),
                    g.title, "", g.category, g.targetDateJalali, g.targetAmountToman.toString(),
                    g.savedAmountToman.toString(), rem.toString(), "ACTIVE", g.notes
                )
            }

            snapshot.debtPayoffGoals.forEach { dg ->
                val ob = obById[dg.obligationId]
                appendCsvRow(
                    "DEBT_PAYOFF_GOAL", dg.id.toString(), dg.obligationId.toString(),
                    ob?.title ?: "Obligation #${dg.obligationId}", "", "DEBT_GOAL",
                    dg.targetPayoffDateJalali, dg.monthlyCommitmentToman.toString(), "0", "0", "TARGETED", dg.note
                )
            }

            snapshot.recurringBills.forEach { rb ->
                appendCsvRow(
                    "RECURRING_BILL", rb.id.toString(), "", rb.title, "", rb.category,
                    "day_${rb.dueDayOfMonth}", rb.amountToman.toString(), "0", "0",
                    if (rb.isActive) "ACTIVE" else "PAUSED", rb.notes
                )
            }

            snapshot.events.forEach { ev ->
                appendCsvRow(
                    "CALENDAR_EVENT", ev.id.toString(), ev.obligationId?.toString().orEmpty(),
                    ev.title, ev.counterpartyName, ev.eventType, ev.dateJalali,
                    ev.amountToman.toString(), "0", "0",
                    if (ev.isCompleted) "COMPLETED" else "PENDING", ev.notes
                )
            }
        }
    }

    /**
     * Writes an exported JSON or CSV artifact directly to a user-selected Android Storage Access
     * Framework document [uri] (zero storage permissions required).
     */
    fun writeArtifactToUri(
        context: Context,
        uri: Uri,
        artifact: FinancialBackupArtifact
    ): Result<Int> = runCatching {
        val bytes = artifact.content.toByteArray(StandardCharsets.UTF_8)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("دسترسی به مسیر ذخیره‌سازی فایل میسر نشد.")
        bytes.size
    }

    /**
     * Writes the JSON or CSV backup file to `cacheDir/reports/` and opens Android's native
     * share sheet via `FileProvider` so users can back it up to Drive, Telegram, Email, or Files.
     */
    fun shareArtifactViaFileProvider(
        context: Context,
        artifact: FinancialBackupArtifact
    ): Result<File> = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val targetFile = File(reportsDir, artifact.fileName)
        targetFile.writeBytes(artifact.content.toByteArray(StandardCharsets.UTF_8))

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, artifact.fileName)
            putExtra(Intent.EXTRA_TEXT, "فایل پشتیبان مالی ترازینو (${artifact.format.labelFa})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "اشتراک‌گذاری پشتیبان مالی").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        targetFile
    }

    private fun <T> StringBuilder.appendJsonArray(
        key: String,
        items: List<T>,
        trailingComma: Boolean,
        serializeItem: (T) -> String
    ) {
        if (items.isEmpty()) {
            append("  \"$key\": []")
            if (trailingComma) appendLine(",") else appendLine()
            return
        }
        appendLine("  \"$key\": [")
        items.forEachIndexed { idx, item ->
            append("    ")
            append(serializeItem(item))
            if (idx < items.lastIndex) appendLine(",") else appendLine()
        }
        append("  ]")
        if (trailingComma) appendLine(",") else appendLine()
    }

    internal fun jsonStr(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format("\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun StringBuilder.appendCsvRow(vararg fields: String) {
        fields.forEachIndexed { idx, field ->
            if (idx > 0) append(',')
            append(escapeCsvField(field))
        }
        append("\r\n")
    }

    internal fun escapeCsvField(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        // Guard against spreadsheet formula injection (=, +, -, @ at start)
        val safe = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '@')) {
            "'$cleaned"
        } else {
            cleaned
        }
        val needsQuotes = safe.contains(',') || safe.contains('"') || safe.contains('\n')
        return if (needsQuotes) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }
}
