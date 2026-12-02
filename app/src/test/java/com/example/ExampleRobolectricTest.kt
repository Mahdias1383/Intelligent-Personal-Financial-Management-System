package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationEntity
import com.example.data.SeedDataEngine
import com.example.data.TarazinoDatabase
import com.example.export.ReportExportEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app_name, verify hierarchical seed tree in Room and generate A4 PDF report`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ترازینو", appName)

        // Verify hierarchical seed counterparties (SnappPay & DigiPay under BNPL_PLATFORM) in Room
        val db = Room.inMemoryDatabaseBuilder(context, TarazinoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.tarazinoDao()
        SeedDataEngine.populateRealisticIranianSeedData(dao)

        val counterparties = dao.observeAllCounterparties().first()
        val obligations = dao.observeAllObligations().first()
        val installments = dao.observeAllInstallments().first()

        val bnplProviders = counterparties.filter { it.categoryEnum == EntityCategory.BNPL_PLATFORM }
        assertTrue(bnplProviders.any { it.name.contains("اسنپ‌پی") })
        assertTrue(bnplProviders.any { it.name.contains("دیجی‌پی") })
        assertTrue(obligations.size >= 8)
        assertTrue(installments.isNotEmpty())
        db.close()

        val cp = CounterpartyEntity(id = 1L, name = "اسنپ‌پی (SnappPay)", category = EntityCategory.BNPL_PLATFORM.name)
        val ob = ObligationEntity(
            id = 1L,
            counterpartyId = 1L,
            title = "خرید اقساطی لپ‌تاپ ایسوس",
            principalAmountToman = 16_000_000L,
            firstDueDateJalali = "1405/08/22"
        )
        val inst = InstallmentEntity(
            id = 1L,
            obligationId = 1L,
            installmentNumber = 1,
            title = "قسط ۱ اسنپ‌پی",
            dueDateJalali = "1405/08/22",
            amountToman = 4_000_000L,
            paidAmountToman = 4_000_000L,
            status = InstallmentStatus.PAID.name
        )
        val payload = ReportExportEngine.buildReportPayload(
            reportTitleFa = "گزارش تست ترازینو",
            subtitleFa = "تست رندر A4",
            obligations = listOf(ob),
            installments = listOf(inst),
            counterparties = listOf(cp)
        )
        val pdfFile = ReportExportEngine.generateStandardA4PdfFile(context, payload)
        assertTrue(pdfFile.exists() && pdfFile.length() > 0L)
    }

    @Test
    fun `release database initialization starts completely empty and blocks sample triggers`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val releaseDb = TarazinoDatabase.createInMemoryForVerification(
            context = context,
            isDebugBuild = false,
            enableSampleDataFlag = false,
            seedDispatcher = kotlinx.coroutines.Dispatchers.Unconfined,
            allowMainThreadQueries = true
        )
        val dao = releaseDb.tarazinoDao()
        val repo = com.example.data.TarazinoRepository(
            context = context,
            dao = dao,
            isSampleDataEnabled = false
        )

        // Trigger Room onCreate + repository first launch & manual reload attempt
        repo.ensureSeedDataLoadedIfFirstLaunch()
        val reloaded = repo.reloadDemoSeedData()

        assertTrue(!reloaded)
        assertTrue(dao.getAllCounterpartiesOnce().isEmpty())
        assertTrue(dao.getAllObligationsOnce().isEmpty())
        assertTrue(dao.getAllInstallmentsOnce().isEmpty())
        assertTrue(dao.getAllSubRecordsOnce().isEmpty())
        releaseDb.close()
    }

    @Test
    fun `debug database initialization conditionally imports sample data on create`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val debugDb = TarazinoDatabase.createInMemoryForVerification(
            context = context,
            isDebugBuild = true,
            enableSampleDataFlag = true,
            seedDispatcher = kotlinx.coroutines.Dispatchers.IO,
            allowMainThreadQueries = true
        )
        val dao = debugDb.tarazinoDao()

        // Observing triggers Room open + Callback.onCreate async seed on Dispatchers.IO
        val counterparties = kotlinx.coroutines.withTimeout(5_000L) {
            dao.observeAllCounterparties().first { it.isNotEmpty() }
        }
        val obligations = kotlinx.coroutines.withTimeout(5_000L) {
            dao.observeAllObligations().first { it.size >= 8 }
        }
        val installments = kotlinx.coroutines.withTimeout(5_000L) {
            dao.observeAllInstallments().first { it.isNotEmpty() }
        }

        assertTrue(counterparties.isNotEmpty())
        assertTrue(obligations.size >= 8)
        assertTrue(installments.isNotEmpty())
        debugDb.close()
    }

    @Test
    fun `firebase ai voice expense json parser and automatic Room persistence work end to end`() = runBlocking {
        // 1. Verify structured JSON parsing for "Spent 500k on food"
        val jsonFood = """
            {
              "amountToman": 500000,
              "categoryKey": "FOOD",
              "expenseTitleFa": "هزینه خوراک و غذا",
              "matchedKeyword": "food",
              "confidenceScorePercent": 97,
              "aiReasoningFa": "مبلغ ۵۰۰ هزار تومان بر اساس واژه food در دسته خوراک ثبت شد.",
              "isValidAmount": true
            }
        """.trimIndent()
        val parsedFood = com.example.ai.FirebaseAiVoiceExpenseService.parseStructuredAiJson(
            rawTranscript = "Spent 500k on food",
            jsonString = jsonFood
        )
        assertTrue(parsedFood.isValidAmount)
        assertEquals(500_000L, parsedFood.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.FOOD, parsedFood.categoryIconKey)
        assertEquals("هزینه خوراک و غذا", parsedFood.expenseTitleFa)
        assertEquals(97, parsedFood.confidenceScorePercent)
        assertTrue(!parsedFood.isPlaceholderAiResponse)

        // 2. Verify unknown category fallback and confidence clamping
        val jsonUnknownCat = """
            {
              "amountToman": 1200000,
              "categoryKey": "NON_EXISTENT_CATEGORY",
              "expenseTitleFa": "",
              "matchedKeyword": "misc",
              "confidenceScorePercent": 145,
              "aiReasoningFa": "دسته پیش‌فرض انتخاب شد.",
              "isValidAmount": true
            }
        """.trimIndent()
        val parsedFallback = com.example.ai.FirebaseAiVoiceExpenseService.parseStructuredAiJson(
            rawTranscript = "1.2m misc",
            jsonString = jsonUnknownCat
        )
        assertTrue(parsedFallback.isValidAmount)
        assertEquals(com.example.data.BudgetCategoryIconKey.OTHER, parsedFallback.categoryIconKey)
        assertEquals(100, parsedFallback.confidenceScorePercent)

        // 3. Verify zero/invalid amount rejection
        val jsonNoAmount = """
            {
              "amountToman": 0,
              "categoryKey": "FOOD",
              "expenseTitleFa": "ناهار",
              "matchedKeyword": "lunch",
              "confidenceScorePercent": 30,
              "aiReasoningFa": "مبلغی ذکر نشده است.",
              "isValidAmount": false
            }
        """.trimIndent()
        val parsedInvalid = com.example.ai.FirebaseAiVoiceExpenseService.parseStructuredAiJson(
            rawTranscript = "had lunch today",
            jsonString = jsonNoAmount
        )
        assertTrue(!parsedInvalid.isValidAmount)
        assertEquals(0L, parsedInvalid.amountToman)

        // 4. Verify automatic Room persistence (budget category + itemized paid voice expense record)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TarazinoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.tarazinoDao()
        val repo = com.example.data.TarazinoRepository(
            context = context,
            dao = dao,
            isSampleDataEnabled = false
        )

        val savedRecord = repo.recordVoiceParsedExpenseToDatabase(
            parsed = parsedFood,
            yearMonthJalali = "1405/09"
        )
        assertTrue(savedRecord.wasNewCategoryCreated)
        assertEquals(500_000L, savedRecord.updatedCategory.actualSpentToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.FOOD, savedRecord.updatedCategory.iconKeyEnum)

        val savedCategories = dao.getAllBudgetCategoriesOnce().filter { it.yearMonthJalali == "1405/09" }
        assertEquals(1, savedCategories.size)
        assertEquals(500_000L, savedCategories.first().actualSpentToman)

        val obligations = dao.getAllObligationsOnce()
        val installments = dao.getAllInstallmentsOnce()
        assertTrue(obligations.any { it.title == "هزینه خوراک و غذا" })
        assertTrue(installments.any { it.amountToman == 500_000L && it.statusEnum == InstallmentStatus.PAID })
        db.close()
    }
}
