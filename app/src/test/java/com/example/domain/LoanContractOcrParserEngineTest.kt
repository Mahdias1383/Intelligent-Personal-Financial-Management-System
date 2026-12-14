package com.example.domain

import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanContractOcrParserEngineTest {

    @Test
    fun parsePersianBankLoanContract_convertsRialExtractsInterestDateAndCount() {
        val ocrText = """
            قرارداد اعطای تسهیلات مرابحه - بانک ملت
            شماره قرارداد: MLT-1405-8821
            مبلغ کل تسهیلات: 1,200,000,000 ریال
            نرخ سود سالانه: ۲۳٪
            تعداد اقساط: ۲۴ ماهه
            مبلغ هر قسط: 62,850,000 ریال
            تاریخ اولین سررسید: ۱۴۰۵/۰۹/۱۵
        """.trimIndent()

        val result = LoanContractOcrParserEngine.parseRecognizedText(ocrText, todayJalali = "1405/08/25")

        assertEquals(ScannedDocumentType.LOAN_CONTRACT, result.detectedDocumentType)
        assertEquals(EntityCategory.BANK, result.suggestedCategory)
        assertEquals("بانک ملت", result.detectedCounterpartyName)
        assertTrue(result.detectedRialUnit)
        assertEquals(120_000_000L, result.principalAmountToman)
        assertEquals(6_285_000L, result.installmentAmountToman)
        assertEquals(24, result.installmentCount)
        assertEquals(23.0, result.annualInterestRatePercent ?: 0.0, 0.01)
        assertEquals("1405/09/15", result.firstDueDateJalali)
        assertEquals("MLT-1405-8821", result.trackingCode)
        // 6,285,000 * 24 = 150,840,000 - 120,000,000 = 30,840,000 Toman total profit
        assertEquals(30_840_000L, result.computedProfitOrFeeToman)
        assertTrue(result.confidenceScore >= 85)
        assertFalse(result.isLikelySinglePaymentReceipt)
    }

    @Test
    fun parseEnglishLoanContract_convertsGregorianDateAndCalculatesAmortizedInterest() {
        val ocrText = """
            AUTO LOAN AGREEMENT
            Lender: Meridian Credit Bank
            Contract #: LN-90452
            Loan Amount: 50,000,000
            APR: 18.5%
            Loan Term: 12 months
            First Payment Due Date: 2026-12-15
        """.trimIndent()

        val result = LoanContractOcrParserEngine.parseRecognizedText(ocrText, todayJalali = "1405/08/25")

        assertEquals(ScannedDocumentType.LOAN_CONTRACT, result.detectedDocumentType)
        assertEquals("Meridian Credit Bank", result.detectedCounterpartyName)
        assertEquals(50_000_000L, result.principalAmountToman)
        assertEquals(18.5, result.annualInterestRatePercent ?: 0.0, 0.01)
        assertEquals(12, result.installmentCount)
        assertEquals("LN-90452", result.trackingCode)
        // 2026-12-15 Gregorian -> 1405/09/24 Jalali
        assertEquals("1405/09/24", result.firstDueDateJalali)
        assertNotNull(result.installmentAmountToman)
        assertNotNull(result.computedProfitOrFeeToman)
        assertTrue((result.computedProfitOrFeeToman ?: 0L) > 4_000_000L)
        assertTrue(result.extractionNotesFa.any { it.contains("میلادی") })
    }

    @Test
    fun parsePaymentReceipt_detectsReceiptAndMatchesUnpaidInstallment() {
        val ocrText = """
            رسید پرداخت موفق قسط بانک مهر ایران
            مبلغ واریزی: 4,500,000 تومان
            تاریخ پرداخت: 1405/09/01
            شماره پیگیری: 78451209
        """.trimIndent()

        val extraction = LoanContractOcrParserEngine.parseRecognizedText(ocrText, todayJalali = "1405/09/01")

        assertEquals(ScannedDocumentType.PAYMENT_RECEIPT, extraction.detectedDocumentType)
        assertTrue(extraction.isLikelySinglePaymentReceipt)
        assertEquals(4_500_000L, extraction.installmentAmountToman)
        assertEquals("1405/09/01", extraction.firstDueDateJalali)
        assertEquals("78451209", extraction.trackingCode)

        val installments = listOf(
            InstallmentEntity(
                id = 1L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط اسنپ‌پی",
                amountToman = 1_800_000L,
                dueDateJalali = "1405/09/10",
                status = InstallmentStatus.PENDING.name
            ),
            InstallmentEntity(
                id = 2L,
                obligationId = 11L,
                installmentNumber = 4,
                title = "قسط وام بانک مهر ایران",
                amountToman = 4_500_000L,
                dueDateJalali = "1405/09/01",
                status = InstallmentStatus.PENDING.name
            )
        )

        val matched = LoanContractOcrParserEngine.matchBestUnpaidInstallment(extraction, installments)
        assertNotNull(matched)
        assertEquals(2L, matched?.id)
    }

    @Test
    fun parseBnplInvoice_extractsPersianShorthandMillionsAndCategory() {
        val ocrText = """
            فاکتور خرید اقساطی اسنپ‌پی
            مبلغ کل: 12 میلیون تومان
            تعداد قسط: 4 قسط
            مبلغ هر قسط: 3,000,000 تومان
            سررسید اول: 1405/09/05
        """.trimIndent()

        val result = LoanContractOcrParserEngine.parseRecognizedText(ocrText, todayJalali = "1405/08/25")

        assertEquals(ScannedDocumentType.BNPL_INVOICE, result.detectedDocumentType)
        assertEquals(EntityCategory.BNPL_PLATFORM, result.suggestedCategory)
        assertEquals("اسنپ‌پی", result.detectedCounterpartyName)
        assertEquals(12_000_000L, result.principalAmountToman)
        assertEquals(3_000_000L, result.installmentAmountToman)
        assertEquals(4, result.installmentCount)
        assertEquals(0L, result.computedProfitOrFeeToman)
        assertEquals("1405/09/05", result.firstDueDateJalali)
    }

    @Test
    fun computeAmortizedTotalInterest_matchesExpectedFormula() {
        // 100,000,000 Toman at 24% APR for 12 months => monthly payment ~9,455,960 => total ~113,471,516 => interest ~13,471,516
        val interest = LoanContractOcrParserEngine.computeAmortizedTotalInterest(
            principalToman = 100_000_000L,
            annualInterestPercent = 24.0,
            installmentCount = 12
        )
        assertTrue("Expected ~13.47M interest, got $interest", interest in 13_400_000L..13_550_000L)
    }

    @Test
    fun parseFromSpatialLines_mergesTwoColumnEnglishReceiptAndSetsMlKitOrigins() {
        // Simulates ML Kit returning left-column labels and right-column values in separate blocks
        val mlKitLines = listOf(
            SpatialOcrLine("LOAN RECEIPT", left = 120, top = 20, right = 420, bottom = 52),
            SpatialOcrLine("Principal", left = 40, top = 80, right = 200, bottom = 110),
            SpatialOcrLine("Interest Rate", left = 40, top = 130, right = 220, bottom = 160),
            SpatialOcrLine("Term", left = 40, top = 180, right = 180, bottom = 210),
            SpatialOcrLine("80,000,000", left = 360, top = 82, right = 540, bottom = 112),
            SpatialOcrLine("19.5% p.a.", left = 360, top = 131, right = 520, bottom = 161),
            SpatialOcrLine("36 months", left = 360, top = 181, right = 510, bottom = 211)
        )

        val result = LoanContractOcrParserEngine.parseFromSpatialLines(mlKitLines, todayJalali = "1405/08/25")

        assertEquals(80_000_000L, result.principalAmountToman)
        assertEquals(19.5, result.annualInterestRatePercent ?: 0.0, 0.01)
        assertEquals(36, result.installmentCount)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.principalOrigin)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.interestRateOrigin)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.installmentCountOrigin)
    }

    @Test
    fun parseFromSpatialLines_mergesTwoColumnPersianRtlReceiptCorrectly() {
        // In Persian RTL receipts, labels are on the right (larger x) and values on the left (smaller x)
        val mlKitLines = listOf(
            SpatialOcrLine("اصل تسهیلات", left = 420, top = 100, right = 680, bottom = 134),
            SpatialOcrLine("۲۰۰,۰۰۰,۰۰۰ تومان", left = 60, top = 102, right = 310, bottom = 136),
            SpatialOcrLine("نرخ سود", left = 460, top = 160, right = 680, bottom = 192),
            SpatialOcrLine("۱۸ درصد", left = 90, top = 161, right = 260, bottom = 193),
            SpatialOcrLine("مدت بازپرداخت", left = 410, top = 220, right = 680, bottom = 252),
            SpatialOcrLine("۳ سال", left = 110, top = 221, right = 250, bottom = 253)
        )

        val result = LoanContractOcrParserEngine.parseFromSpatialLines(mlKitLines, todayJalali = "1405/08/25")

        assertEquals(200_000_000L, result.principalAmountToman)
        assertEquals(18.0, result.annualInterestRatePercent ?: 0.0, 0.01)
        assertEquals(36, result.installmentCount)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.principalOrigin)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.interestRateOrigin)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.installmentCountOrigin)
    }

    @Test
    fun parseReceiptWithPrincipalAndInstallment_derivesEffectiveAprWhenRateNotPrinted() {
        // 100M Toman, 12 installments of 9,455,960 Toman => effective APR is ~24.0%
        val ocrText = """
            رسید قرارداد وام بانک سپه
            مبلغ اصل وام: 100,000,000 تومان
            مبلغ هر قسط: 9,455,960 تومان
            قسط شماره 2 از 12
        """.trimIndent()

        val result = LoanContractOcrParserEngine.parseRecognizedText(ocrText, todayJalali = "1405/08/25")

        assertEquals(100_000_000L, result.principalAmountToman)
        assertEquals(12, result.installmentCount)
        assertNotNull(result.annualInterestRatePercent)
        assertEquals(24.0, result.annualInterestRatePercent ?: 0.0, 0.3)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.principalOrigin)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.installmentCountOrigin)
        assertEquals(OcrFieldOrigin.DERIVED_BY_FORMULA, result.interestRateOrigin)
    }

    @Test
    fun parseBillionShorthandAndZeroPercentInterest_extractsAccurately() {
        val ocrText = """
            قرارداد قرض الحسنه بانک رسالت
            اصل وام: 1.5 میلیارد تومان
            بدون سود
            تعداد اقساط: 60x
        """.trimIndent()

        val result = LoanContractOcrParserEngine.parseRecognizedText(ocrText, todayJalali = "1405/08/25")

        assertEquals(1_500_000_000L, result.principalAmountToman)
        assertEquals(0.0, result.annualInterestRatePercent ?: -1.0, 0.01)
        assertEquals(60, result.installmentCount)
        assertEquals(OcrFieldOrigin.EXTRACTED_FROM_TEXT, result.interestRateOrigin)
    }
}

