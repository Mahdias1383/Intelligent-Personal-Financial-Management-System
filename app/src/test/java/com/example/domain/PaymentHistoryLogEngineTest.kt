package com.example.domain

import com.example.core.CurrencyUnit
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentHistoryLogEngineTest {

    private val cpBank = CounterpartyEntity(id = 1L, name = "بانک ملت", category = EntityCategory.BANK.name)
    private val obLoan = ObligationEntity(
        id = 10L,
        counterpartyId = 1L,
        title = "وام مسکن اول",
        category = ObligationCategory.INSTALLMENT_LOAN.name,
        principalAmountToman = 40_000_000L,
        firstDueDateJalali = "1405/08/10",
        customCategoryId = LoanCustomCategoryEngine.BUILT_IN_ID_MORTGAGE
    )

    private val sampleInstallments = listOf(
        // 1. Early paid with tracking code & receipt note
        InstallmentEntity(
            id = 101L,
            obligationId = 10L,
            installmentNumber = 1,
            title = "قسط ۱",
            dueDateJalali = "1405/08/10",
            amountToman = 5_000_000L,
            paidAmountToman = 5_000_000L,
            status = InstallmentStatus.PAID.name,
            paidDateJalali = "1405/08/08",
            trackingCode = "REF-9901",
            note = "انتقال پایا از بانک ملت"
        ),
        // 2. Late paid with late fee
        InstallmentEntity(
            id = 102L,
            obligationId = 10L,
            installmentNumber = 2,
            title = "قسط ۲",
            dueDateJalali = "1405/09/10",
            amountToman = 5_000_000L,
            paidAmountToman = 5_200_000L,
            lateFeeToman = 200_000L,
            status = InstallmentStatus.PAID.name,
            paidDateJalali = "1405/09/14",
            trackingCode = "",
            note = ""
        ),
        // 3. On-time paid with discount
        InstallmentEntity(
            id = 103L,
            obligationId = 10L,
            installmentNumber = 3,
            title = "قسط ۳",
            dueDateJalali = "1405/10/10",
            amountToman = 5_000_000L,
            paidAmountToman = 4_800_000L,
            discountToman = 200_000L,
            status = InstallmentStatus.PAID.name,
            paidDateJalali = "1405/10/10",
            trackingCode = "DISC-77",
            note = "تخفیف خوش‌حسابی"
        ),
        // 4. Partially paid installment
        InstallmentEntity(
            id = 104L,
            obligationId = 10L,
            installmentNumber = 4,
            title = "قسط ۴",
            dueDateJalali = "1405/11/10",
            amountToman = 5_000_000L,
            paidAmountToman = 2_000_000L,
            status = InstallmentStatus.PARTIAL.name,
            paidDateJalali = "1405/11/09",
            trackingCode = "",
            note = "علی‌الحساب مرحله اول"
        ),
        // 5. Unpaid pending installment (MUST be excluded from payment history log)
        InstallmentEntity(
            id = 105L,
            obligationId = 10L,
            installmentNumber = 5,
            title = "قسط ۵",
            dueDateJalali = "1405/12/10",
            amountToman = 5_000_000L,
            paidAmountToman = 0L,
            status = InstallmentStatus.PENDING.name
        )
    )

    @Test
    fun buildPaymentHistoryReport_excludesUnpaidAndComputesStatusesAndKpis() {
        val report = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = sampleInstallments,
            obligations = listOf(obLoan),
            counterparties = listOf(cpBank)
        )

        assertEquals(4, report.allPaidRecordsCount)
        assertEquals(4, report.filteredEntries.size)
        assertEquals(3, report.fullPaidCount)
        assertEquals(2, report.onTimeOrEarlyCount)
        assertEquals(1, report.lateOrFeeCount)
        assertEquals(1, report.partialCount)
        assertEquals(3, report.withReceiptNotesCount)
        assertEquals(1, report.withDiscountCount)
        assertEquals(17_000_000L, report.totalPaidToman)
        assertEquals(200_000L, report.totalLateFeesToman)
        assertEquals(200_000L, report.totalDiscountsToman)
        assertEquals(67, report.onTimeRatePercent) // 2 of 3 full-paid on time/early

        val byId = report.filteredEntries.associateBy { it.installment.id }
        assertEquals(PaymentReceiptStatus.EARLY_PAID, byId[101L]?.receiptStatus)
        assertEquals(PaymentReceiptStatus.LATE_PAID, byId[102L]?.receiptStatus)
        assertEquals(PaymentReceiptStatus.ON_TIME_PAID, byId[103L]?.receiptStatus)
        assertEquals(PaymentReceiptStatus.PARTIAL_PAID, byId[104L]?.receiptStatus)

        // Newest paid first -> 1405/11/09 (id=104) comes first
        assertEquals(104L, report.filteredEntries.first().installment.id)
        assertEquals(4, report.groupedByMonth.size)
    }

    @Test
    fun buildPaymentHistoryReport_filtersByStatusAndReceiptNoteSearch() {
        val lateOnly = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = sampleInstallments,
            obligations = listOf(obLoan),
            counterparties = listOf(cpBank),
            statusFilter = PaymentHistoryStatusFilter.LATE_OR_FEE
        )
        assertEquals(listOf(102L), lateOnly.filteredEntries.map { it.installment.id })

        val partialOnly = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = sampleInstallments,
            obligations = listOf(obLoan),
            counterparties = listOf(cpBank),
            statusFilter = PaymentHistoryStatusFilter.PARTIAL
        )
        assertEquals(listOf(104L), partialOnly.filteredEntries.map { it.installment.id })

        val withNotes = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = sampleInstallments,
            obligations = listOf(obLoan),
            counterparties = listOf(cpBank),
            statusFilter = PaymentHistoryStatusFilter.WITH_RECEIPT_NOTES
        )
        assertEquals(setOf(101L, 103L, 104L), withNotes.filteredEntries.map { it.installment.id }.toSet())

        val searchByTracking = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = sampleInstallments,
            obligations = listOf(obLoan),
            counterparties = listOf(cpBank),
            searchQuery = "REF-9901"
        )
        assertEquals(listOf(101L), searchByTracking.filteredEntries.map { it.installment.id })

        val receiptText = PaymentHistoryLogEngine.formatShareableReceiptText(
            entry = searchByTracking.filteredEntries.first(),
            currencyUnit = CurrencyUnit.TOMAN
        )
        assertTrue(receiptText.contains("REF-9901"))
        assertTrue(receiptText.contains("انتقال پایا از بانک ملت"))
    }
}
