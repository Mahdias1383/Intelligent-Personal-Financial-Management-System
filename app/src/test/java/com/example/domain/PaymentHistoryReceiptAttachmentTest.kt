package com.example.domain

import com.example.core.CurrencyUnit
import com.example.core.ReceiptAttachmentStorageHelper
import com.example.data.CounterpartyEntity
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationCategory
import com.example.data.ObligationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests verifying receipt attachment tracking, search/filtering, shareable text
 * formatting, and attachment filename/PDF helpers in the payment history log.
 */
class PaymentHistoryReceiptAttachmentTest {

    private val sampleCounterparty = CounterpartyEntity(id = 1L, name = "بانک ملت")
    private val sampleObligation = ObligationEntity(
        id = 10L,
        counterpartyId = 1L,
        title = "وام مسکن",
        category = ObligationCategory.INSTALLMENT_LOAN.name,
        principalAmountToman = 50_000_000L,
        firstDueDateJalali = "1405/07/01"
    )

    @Test
    fun `paid installment with receipt attachment only counts as having receipt details and matches search`() {
        val withImageOnly = InstallmentEntity(
            id = 100L,
            obligationId = 10L,
            installmentNumber = 1,
            title = "قسط ۱",
            dueDateJalali = "1405/07/01",
            amountToman = 5_000_000L,
            paidAmountToman = 5_000_000L,
            status = InstallmentStatus.PAID.name,
            paidDateJalali = "1405/07/01",
            trackingCode = "",
            note = "",
            receiptAttachmentUri = "/data/user/0/app/files/payment_receipts/receipt_inst_100.jpg",
            receiptAttachmentLabel = "فیش واریز مهرماه.jpg"
        )
        val withoutDetails = InstallmentEntity(
            id = 101L,
            obligationId = 10L,
            installmentNumber = 2,
            title = "قسط ۲",
            dueDateJalali = "1405/08/01",
            amountToman = 5_000_000L,
            paidAmountToman = 5_000_000L,
            status = InstallmentStatus.PAID.name,
            paidDateJalali = "1405/08/01"
        )

        val fullReport = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = listOf(withImageOnly, withoutDetails),
            obligations = listOf(sampleObligation),
            counterparties = listOf(sampleCounterparty)
        )

        assertEquals(2, fullReport.allPaidRecordsCount)
        assertEquals(1, fullReport.withReceiptAttachmentCount)
        assertEquals(1, fullReport.withReceiptNotesCount)

        val attachedEntry = fullReport.filteredEntries.first { it.installment.id == 100L }
        assertTrue(attachedEntry.hasReceiptAttachment)
        assertTrue(attachedEntry.hasReceiptDetails)
        assertEquals("فیش واریز مهرماه.jpg", attachedEntry.receiptAttachmentLabel)

        // Filtering by WITH_RECEIPT_NOTES should include installments that have a receipt attachment
        val receiptFiltered = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = listOf(withImageOnly, withoutDetails),
            obligations = listOf(sampleObligation),
            counterparties = listOf(sampleCounterparty),
            statusFilter = PaymentHistoryStatusFilter.WITH_RECEIPT_NOTES
        )
        assertEquals(listOf(100L), receiptFiltered.filteredEntries.map { it.installment.id })

        // Searching by attachment label finds the entry
        val searchFiltered = PaymentHistoryLogEngine.buildPaymentHistoryReport(
            installments = listOf(withImageOnly, withoutDetails),
            obligations = listOf(sampleObligation),
            counterparties = listOf(sampleCounterparty),
            searchQuery = "مهرماه"
        )
        assertEquals(listOf(100L), searchFiltered.filteredEntries.map { it.installment.id })

        // Shareable receipt summary includes attachment label
        val shareText = PaymentHistoryLogEngine.formatShareableReceiptText(attachedEntry, CurrencyUnit.TOMAN)
        assertTrue(shareText.contains("پیوست رسید: فیش واریز مهرماه.jpg"))
    }

    @Test
    fun `receipt storage helper accurately detects PDFs and sanitizes attachment labels`() {
        assertTrue(ReceiptAttachmentStorageHelper.isPdfAttachment("/files/receipt_12.PDF"))
        assertTrue(ReceiptAttachmentStorageHelper.isPdfAttachment("bank_statement.pdf"))
        assertFalse(ReceiptAttachmentStorageHelper.isPdfAttachment("/files/receipt_12.jpg"))

        assertEquals(
            "تصویر رسید پرداخت.jpg",
            ReceiptAttachmentStorageHelper.sanitizeDisplayLabel("   ", isPdf = false)
        )
        assertEquals(
            "فایل رسید پرداخت.pdf",
            ReceiptAttachmentStorageHelper.sanitizeDisplayLabel(null, isPdf = true)
        )
        assertEquals(
            "فیش واریز آبان",
            ReceiptAttachmentStorageHelper.sanitizeDisplayLabel("  فیش   واریز\nآبان  ", isPdf = false)
        )
        assertEquals(1, ReceiptAttachmentStorageHelper.computeInSampleSize(800, 600, 1600))
        assertEquals(2, ReceiptAttachmentStorageHelper.computeInSampleSize(3400, 2200, 1600))
    }
}
