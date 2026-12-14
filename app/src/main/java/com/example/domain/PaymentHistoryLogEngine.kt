package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LoanCategoryEntity
import com.example.data.ObligationEntity
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Fine-grained settlement timeliness & completeness classification for a logged payment.
 */
enum class PaymentReceiptStatus(
    val labelFa: String,
    val shortBadgeFa: String
) {
    EARLY_PAID("پرداخت زودهنگام", "زودهنگام"),
    ON_TIME_PAID("پرداخت به‌موقع", "به‌موقع"),
    LATE_PAID("پرداخت با تأخیر", "با تأخیر"),
    PARTIAL_PAID("پرداخت جزئی", "جزئی")
}

/**
 * User-selectable status filter chips for the Detailed Payment History Log.
 */
enum class PaymentHistoryStatusFilter(val labelFa: String) {
    ALL("همه پرداخت‌ها"),
    PAID_FULL("تسویه کامل"),
    ON_TIME_OR_EARLY("به‌موقع / زودهنگام"),
    LATE_OR_FEE("با تأخیر / جریمه"),
    PARTIAL("پرداخت جزئی"),
    WITH_RECEIPT_NOTES("دارای یادداشت / رسید"),
    WITH_DISCOUNT("دارای تخفیف")
}

/**
 * Sort orders for the Payment History Log.
 */
enum class PaymentHistorySortOrder(val labelFa: String) {
    NEWEST_FIRST("جدیدترین پرداخت"),
    OLDEST_FIRST("قدیمی‌ترین پرداخت"),
    HIGHEST_AMOUNT("بیشترین مبلغ"),
    LOWEST_AMOUNT("کمترین مبلغ")
}

/**
 * Rich, immutable record representing a paid or partially paid installment with receipt details.
 */
data class PaymentHistoryLogEntry(
    val installment: InstallmentEntity,
    val obligation: ObligationEntity?,
    val obligationTitle: String,
    val counterpartyName: String,
    val category: LoanCategoryEntity?,
    val paidAmountToman: Long,
    val effectiveTotalToman: Long,
    val remainingToman: Long,
    val lateFeeToman: Long,
    val discountToman: Long,
    val dueDateJalali: String,
    val paidDateJalali: String,
    val paidYearMonthJalali: String,
    val paidMonthLabelFa: String,
    val trackingCode: String,
    val receiptNote: String,
    val receiptAttachmentUri: String = "",
    val receiptAttachmentLabel: String = "",
    val hasReceiptAttachment: Boolean = false,
    val hasReceiptDetails: Boolean,
    val receiptStatus: PaymentReceiptStatus,
    val daysDeltaFromDue: Int,
    val timelinessSummaryFa: String
)

/**
 * Monthly Jalali grouping of payment history entries with monthly subtotal.
 */
data class PaymentHistoryMonthGroup(
    val yearMonthJalali: String,
    val monthTitleFa: String,
    val entries: List<PaymentHistoryLogEntry>,
    val monthPaidTotalToman: Long,
    val monthEntryCount: Int
)

/**
 * Complete evaluated report for the Detailed Payment History Log.
 */
data class PaymentHistoryLogReport(
    val allPaidRecordsCount: Int,
    val filteredEntries: List<PaymentHistoryLogEntry>,
    val groupedByMonth: List<PaymentHistoryMonthGroup>,
    val totalPaidToman: Long,
    val totalLateFeesToman: Long,
    val totalDiscountsToman: Long,
    val fullPaidCount: Int,
    val onTimeOrEarlyCount: Int,
    val lateOrFeeCount: Int,
    val partialCount: Int,
    val withReceiptNotesCount: Int,
    val withReceiptAttachmentCount: Int = 0,
    val withDiscountCount: Int,
    val onTimeRatePercent: Int
)

/**
 * Pure JVM engine building the filterable, searchable, monthly-grouped Detailed Payment History Log
 * with receipt notes, tracking codes, and payment timeliness analytics.
 */
object PaymentHistoryLogEngine {

    /**
     * Evaluates all paid & partially paid installments, applies status, category, and text search
     * filters, sorts them, and returns monthly Jalali groupings and KPI summaries.
     */
    fun buildPaymentHistoryReport(
        installments: List<InstallmentEntity>,
        obligations: List<ObligationEntity>,
        counterparties: List<CounterpartyEntity>,
        loanCategories: List<LoanCategoryEntity> = LoanCustomCategoryEngine.BUILT_IN_STARTER_CATEGORIES,
        statusFilter: PaymentHistoryStatusFilter = PaymentHistoryStatusFilter.ALL,
        categoryIdFilter: Long? = null,
        searchQuery: String = "",
        sortOrder: PaymentHistorySortOrder = PaymentHistorySortOrder.NEWEST_FIRST
    ): PaymentHistoryLogReport {
        val obMap = obligations.associateBy { it.id }
        val cpMap = counterparties.associateBy { it.id }

        // Include every installment that has been fully paid OR has a recorded partial payment > 0
        val paidInstallments = installments.filter { inst ->
            inst.statusEnum == InstallmentStatus.PAID ||
                inst.statusEnum == InstallmentStatus.PARTIAL ||
                inst.paidAmountToman > 0L
        }

        val allEntries = paidInstallments.map { inst ->
            val ob = obMap[inst.obligationId]
            val cp = ob?.let { cpMap[it.counterpartyId] }
            val resolvedCategory = ob?.let {
                LoanCustomCategoryEngine.resolveCategoryForObligation(it, loanCategories)
            }

            val canonicalDue = JalaliCalendarEngine.normalizeJalaliDate(inst.dueDateJalali)
            val canonicalPaid = if (inst.paidDateJalali.isNotBlank() && JalaliCalendarEngine.isValidJalaliDate(inst.paidDateJalali)) {
                JalaliCalendarEngine.normalizeJalaliDate(inst.paidDateJalali)
            } else {
                canonicalDue
            }
            val parsedPaid = JalaliCalendarEngine.parseJalali(canonicalPaid)
            val paidYm = parsedPaid.formatMonthPrefix()
            val paidMonthLabel = JalaliCalendarEngine.formatJalaliMonthYear(parsedPaid.year, parsedPaid.month)

            val daysDelta = JalaliCalendarEngine.diffJalaliDays(canonicalDue, canonicalPaid)
            val isFullyPaid = inst.statusEnum == InstallmentStatus.PAID && inst.remainingToman <= 0L

            val receiptStatus = when {
                !isFullyPaid -> PaymentReceiptStatus.PARTIAL_PAID
                daysDelta > 0 || inst.lateFeeToman > 0L -> PaymentReceiptStatus.LATE_PAID
                daysDelta < 0 -> PaymentReceiptStatus.EARLY_PAID
                else -> PaymentReceiptStatus.ON_TIME_PAID
            }

            val timelinessFa = when (receiptStatus) {
                PaymentReceiptStatus.PARTIAL_PAID -> "پرداخت جزئی • باقی‌مانده فعال"
                PaymentReceiptStatus.EARLY_PAID -> "${PersianCurrencyEngine.toPersianDigits(abs(daysDelta).toString())} روز زودتر از سررسید"
                PaymentReceiptStatus.ON_TIME_PAID -> "پرداخت دقیق در روز سررسید"
                PaymentReceiptStatus.LATE_PAID -> if (daysDelta > 0) {
                    "${PersianCurrencyEngine.toPersianDigits(daysDelta.toString())} روز پس از سررسید"
                } else {
                    "تسویه همراه با جریمه دیرکرد"
                }
            }

            val cleanTracking = inst.trackingCode.trim()
            val cleanNote = inst.note.trim()
            val cleanAttachmentUri = inst.receiptAttachmentUri.trim()
            val cleanAttachmentLabel = inst.receiptAttachmentLabel.trim()
            val hasAttachment = cleanAttachmentUri.isNotBlank()

            PaymentHistoryLogEntry(
                installment = inst,
                obligation = ob,
                obligationTitle = ob?.title ?: inst.title,
                counterpartyName = cp?.name ?: "طرف‌حساب",
                category = resolvedCategory,
                paidAmountToman = if (inst.paidAmountToman > 0L) inst.paidAmountToman else inst.effectiveTotalToman,
                effectiveTotalToman = inst.effectiveTotalToman,
                remainingToman = inst.remainingToman,
                lateFeeToman = inst.lateFeeToman.coerceAtLeast(0L),
                discountToman = inst.discountToman.coerceAtLeast(0L),
                dueDateJalali = canonicalDue,
                paidDateJalali = canonicalPaid,
                paidYearMonthJalali = paidYm,
                paidMonthLabelFa = paidMonthLabel,
                trackingCode = cleanTracking,
                receiptNote = cleanNote,
                receiptAttachmentUri = cleanAttachmentUri,
                receiptAttachmentLabel = cleanAttachmentLabel,
                hasReceiptAttachment = hasAttachment,
                hasReceiptDetails = cleanTracking.isNotBlank() || cleanNote.isNotBlank() || hasAttachment,
                receiptStatus = receiptStatus,
                daysDeltaFromDue = daysDelta,
                timelinessSummaryFa = timelinessFa
            )
        }

        // Global status counts (before applying statusFilter so filter badges show exact counts)
        val categoryScoped = if (categoryIdFilter != null) {
            allEntries.filter { it.category?.id == categoryIdFilter }
        } else {
            allEntries
        }

        val fullPaidCount = categoryScoped.count { it.receiptStatus != PaymentReceiptStatus.PARTIAL_PAID }
        val onTimeOrEarlyCount = categoryScoped.count {
            it.receiptStatus == PaymentReceiptStatus.ON_TIME_PAID ||
                it.receiptStatus == PaymentReceiptStatus.EARLY_PAID
        }
        val lateOrFeeCount = categoryScoped.count { it.receiptStatus == PaymentReceiptStatus.LATE_PAID }
        val partialCount = categoryScoped.count { it.receiptStatus == PaymentReceiptStatus.PARTIAL_PAID }
        val withReceiptNotesCount = categoryScoped.count { it.hasReceiptDetails }
        val withReceiptAttachmentCount = categoryScoped.count { it.hasReceiptAttachment }
        val withDiscountCount = categoryScoped.count { it.discountToman > 0L }

        val normalizedQuery = normalizeText(searchQuery)

        val filtered = categoryScoped
            .filter { entry ->
                val matchesStatus = when (statusFilter) {
                    PaymentHistoryStatusFilter.ALL -> true
                    PaymentHistoryStatusFilter.PAID_FULL -> entry.receiptStatus != PaymentReceiptStatus.PARTIAL_PAID
                    PaymentHistoryStatusFilter.ON_TIME_OR_EARLY ->
                        entry.receiptStatus == PaymentReceiptStatus.ON_TIME_PAID ||
                            entry.receiptStatus == PaymentReceiptStatus.EARLY_PAID
                    PaymentHistoryStatusFilter.LATE_OR_FEE ->
                        entry.receiptStatus == PaymentReceiptStatus.LATE_PAID
                    PaymentHistoryStatusFilter.PARTIAL ->
                        entry.receiptStatus == PaymentReceiptStatus.PARTIAL_PAID
                    PaymentHistoryStatusFilter.WITH_RECEIPT_NOTES -> entry.hasReceiptDetails
                    PaymentHistoryStatusFilter.WITH_DISCOUNT -> entry.discountToman > 0L
                }
                if (!matchesStatus) return@filter false

                if (normalizedQuery.isEmpty()) return@filter true
                val searchable = listOf(
                    entry.obligationTitle,
                    entry.installment.title,
                    entry.counterpartyName,
                    entry.trackingCode,
                    entry.receiptNote,
                    entry.receiptAttachmentLabel,
                    entry.paidDateJalali,
                    entry.dueDateJalali,
                    entry.category?.name.orEmpty()
                ).joinToString(" ")
                normalizeText(searchable).contains(normalizedQuery)
            }
            .let { list ->
                when (sortOrder) {
                    PaymentHistorySortOrder.NEWEST_FIRST -> list.sortedWith(
                        compareByDescending<PaymentHistoryLogEntry> { it.paidDateJalali }
                            .thenByDescending { it.installment.id }
                    )
                    PaymentHistorySortOrder.OLDEST_FIRST -> list.sortedWith(
                        compareBy<PaymentHistoryLogEntry> { it.paidDateJalali }
                            .thenBy { it.installment.id }
                    )
                    PaymentHistorySortOrder.HIGHEST_AMOUNT -> list.sortedWith(
                        compareByDescending<PaymentHistoryLogEntry> { it.paidAmountToman }
                            .thenByDescending { it.paidDateJalali }
                    )
                    PaymentHistorySortOrder.LOWEST_AMOUNT -> list.sortedWith(
                        compareBy<PaymentHistoryLogEntry> { it.paidAmountToman }
                            .thenByDescending { it.paidDateJalali }
                    )
                }
            }

        // Group filtered results by Jalali Year-Month while preserving sort direction
        val grouped = linkedMapOf<String, MutableList<PaymentHistoryLogEntry>>()
        filtered.forEach { entry ->
            grouped.getOrPut(entry.paidYearMonthJalali) { mutableListOf() }.add(entry)
        }
        val monthGroups = grouped.map { (ym, items) ->
            PaymentHistoryMonthGroup(
                yearMonthJalali = ym,
                monthTitleFa = items.first().paidMonthLabelFa,
                entries = items,
                monthPaidTotalToman = items.sumOf { it.paidAmountToman },
                monthEntryCount = items.size
            )
        }

        val totalPaid = filtered.sumOf { it.paidAmountToman }
        val totalLateFees = filtered.sumOf { it.lateFeeToman }
        val totalDiscounts = filtered.sumOf { it.discountToman }
        val onTimeRate = if (fullPaidCount > 0) {
            ((onTimeOrEarlyCount.toDouble() / fullPaidCount.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            100
        }

        return PaymentHistoryLogReport(
            allPaidRecordsCount = categoryScoped.size,
            filteredEntries = filtered,
            groupedByMonth = monthGroups,
            totalPaidToman = totalPaid,
            totalLateFeesToman = totalLateFees,
            totalDiscountsToman = totalDiscounts,
            fullPaidCount = fullPaidCount,
            onTimeOrEarlyCount = onTimeOrEarlyCount,
            lateOrFeeCount = lateOrFeeCount,
            partialCount = partialCount,
            withReceiptNotesCount = withReceiptNotesCount,
            withReceiptAttachmentCount = withReceiptAttachmentCount,
            withDiscountCount = withDiscountCount,
            onTimeRatePercent = onTimeRate
        )
    }

    /**
     * Generates a clean, shareable/copyable Persian payment receipt summary text.
     */
    fun formatShareableReceiptText(
        entry: PaymentHistoryLogEntry,
        currencyUnit: CurrencyUnit
    ): String {
        val sb = StringBuilder()
        sb.appendLine("رسید پرداخت قسط — ترازینو")
        sb.appendLine("پرونده: ${entry.obligationTitle} (${entry.counterpartyName})")
        sb.appendLine("عنوان قسط: ${entry.installment.title}")
        sb.appendLine("مبلغ پرداخت‌شده: ${PersianCurrencyEngine.formatAmount(entry.paidAmountToman, currencyUnit)}")
        sb.appendLine("تاریخ پرداخت: ${JalaliCalendarEngine.formatJalaliShortText(entry.paidDateJalali)}")
        sb.appendLine("تاریخ سررسید: ${JalaliCalendarEngine.formatJalaliShortText(entry.dueDateJalali)}")
        sb.appendLine("وضعیت تسویه: ${entry.receiptStatus.labelFa} (${entry.timelinessSummaryFa})")
        if (entry.lateFeeToman > 0L) {
            sb.appendLine("جریمه دیرکرد: ${PersianCurrencyEngine.formatAmount(entry.lateFeeToman, currencyUnit)}")
        }
        if (entry.discountToman > 0L) {
            sb.appendLine("تخفیف خوش‌حسابی: ${PersianCurrencyEngine.formatAmount(entry.discountToman, currencyUnit)}")
        }
        if (entry.trackingCode.isNotBlank()) {
            sb.appendLine("کد پیگیری / شماره رسید: ${entry.trackingCode}")
        }
        if (entry.receiptNote.isNotBlank()) {
            sb.appendLine("یادداشت رسید: ${entry.receiptNote}")
        }
        if (entry.hasReceiptAttachment) {
            val label = entry.receiptAttachmentLabel.ifBlank { "فایل رسید پیوست‌شده" }
            sb.appendLine("پیوست رسید: $label")
        }
        return sb.toString().trim()
    }

    private fun normalizeText(raw: String): String {
        return PersianCurrencyEngine.toEnglishDigits(raw)
            .trim()
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .lowercase()
    }
}
