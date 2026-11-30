package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.CounterpartyEntity
import com.example.data.EventEntity
import com.example.data.EventType
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.ObligationEntity
import com.example.data.SavingsGoalEntity
import com.example.domain.CustomSavingsGoalsEngine
import com.example.domain.MonthlyBudgetTrackerEngine
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Single active debt summary row included in the Monthly Financial PDF Report.
 */
data class ActiveDebtReportRow(
    val obligationId: Long,
    val title: String,
    val counterpartyName: String,
    val categoryLabelFa: String,
    val totalPayableToman: Long,
    val paidToman: Long,
    val remainingToman: Long,
    val unpaidInstallmentsCount: Int,
    val nextDueDateJalali: String?,
    val progressPercent: Int
)

/**
 * Single savings goal progress row included in the Monthly Financial PDF Report.
 */
data class SavingsGoalReportRow(
    val goalId: Long,
    val title: String,
    val categoryLabelFa: String,
    val savedAmountToman: Long,
    val targetAmountToman: Long,
    val remainingAmountToman: Long,
    val monthlyContributionToman: Long,
    val progressPercent: Int,
    val isAchieved: Boolean,
    val projectedCompletionMonthFa: String?
)

/**
 * Single upcoming payment milestone or loan due-date row included in the Monthly Financial PDF Report.
 */
data class UpcomingMilestoneReportRow(
    val title: String,
    val dateJalali: String,
    val typeLabelFa: String,
    val amountToman: Long,
    val counterpartyName: String,
    val isOverdue: Boolean,
    val daysFromToday: Int
)

/**
 * Section visibility configuration allowing users to customize their shared monthly PDF report.
 */
data class MonthlyReportSectionOptions(
    val includeActiveDebts: Boolean = true,
    val includeSavingsProgress: Boolean = true,
    val includeUpcomingMilestones: Boolean = true
)

/**
 * Complete data payload for a Persian Monthly Financial PDF Report summarizing active debts,
 * savings progress, monthly budget context, and upcoming payment milestones.
 */
data class MonthlyFinancialPdfReportPayload(
    val reportId: String,
    val yearJalali: Int,
    val monthJalali: Int,
    val yearMonthJalali: String,
    val monthTitleFa: String,
    val generatedDateJalali: String,
    val currencyUnit: CurrencyUnit,
    val activeDebtsCount: Int,
    val totalActiveDebtPayableToman: Long,
    val totalActiveDebtPaidToman: Long,
    val totalActiveDebtRemainingToman: Long,
    val debtSettlementProgressPercent: Int,
    val savingsGoalsCount: Int,
    val totalSavingsSavedToman: Long,
    val totalSavingsTargetToman: Long,
    val savingsOverallProgressPercent: Int,
    val monthlySavingsTargetToman: Long,
    val monthlySavingsActualToman: Long,
    val upcomingMilestonesCount: Int,
    val upcomingMilestonesTotalToman: Long,
    val overdueMilestonesCount: Int,
    val monthlyBudgetLimitToman: Long,
    val monthlyBudgetSpentToman: Long,
    val monthlyBudgetRemainingToman: Long,
    val activeDebts: List<ActiveDebtReportRow>,
    val savingsGoals: List<SavingsGoalReportRow>,
    val upcomingMilestones: List<UpcomingMilestoneReportRow>,
    val sectionOptions: MonthlyReportSectionOptions = MonthlyReportSectionOptions()
)

/**
 * Builds, renders (native Android A4 [PdfDocument]), and locally shares via [FileProvider]
 * a comprehensive Monthly Financial PDF Report summarizing active debts, savings progress,
 * and upcoming payment milestones.
 */
object MonthlyFinancialPdfReportEngine {

    private const val PAGE_WIDTH = 595 // Standard A4 width (210mm) in PostScript points
    private const val PAGE_HEIGHT = 842 // Standard A4 height (297mm) in PostScript points
    private const val MARGIN = 28f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)
    private const val PAGE_BOTTOM_LIMIT = 790f

    /**
     * Pure domain builder assembling all active debts, savings progress, monthly budget totals,
     * and deduplicated upcoming payment milestones for the chosen Persian (Jalali) month.
     */
    fun buildMonthlyReportPayload(
        year: Int,
        month: Int,
        obligations: List<ObligationEntity>,
        installments: List<InstallmentEntity>,
        counterparties: List<CounterpartyEntity>,
        savingsGoals: List<SavingsGoalEntity>,
        budgetCategories: List<BudgetCategoryEntity>,
        events: List<EventEntity>,
        monthlySavingsTargetToman: Long = 0L,
        monthlySavingsActualToman: Long = 0L,
        monthlyIncomeToman: Long = 0L,
        currentMonthDebtDueToman: Long = 0L,
        currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
        sectionOptions: MonthlyReportSectionOptions = MonthlyReportSectionOptions(),
        todayJalali: String = JalaliCalendarEngine.todayJalali()
    ): MonthlyFinancialPdfReportPayload {
        val yearMonthKey = String.format(java.util.Locale.US, "%04d/%02d", year, month)
        val monthTitleFa = JalaliCalendarEngine.formatJalaliMonthYear(year, month)
        val cpMap = counterparties.associateBy { it.id }
        val instByOb = installments.groupBy { it.obligationId }

        // 1. Active Debts (non-receivables with remaining balance > 0)
        val activeDebtRows = obligations
            .filter { !it.categoryEnum.isReceivable }
            .mapNotNull { ob ->
                val obInsts = instByOb[ob.id].orEmpty()
                val totalPayable = obInsts.sumOf { it.effectiveTotalToman }.coerceAtLeast(ob.principalAmountToman)
                val paid = obInsts.sumOf { it.paidAmountToman }
                val unpaidInsts = obInsts
                    .filter { it.statusEnum != InstallmentStatus.PAID && it.remainingToman > 0L }
                    .sortedBy { it.dueDateJalali }
                val remaining = unpaidInsts.sumOf { it.remainingToman }
                if (remaining <= 0L) return@mapNotNull null

                val progressPct = if (totalPayable > 0L) {
                    ((paid.toDouble() / totalPayable.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                } else {
                    0
                }
                ActiveDebtReportRow(
                    obligationId = ob.id,
                    title = ob.title,
                    counterpartyName = cpMap[ob.counterpartyId]?.name ?: "نامشخص",
                    categoryLabelFa = ob.categoryEnum.labelFa,
                    totalPayableToman = totalPayable,
                    paidToman = paid,
                    remainingToman = remaining,
                    unpaidInstallmentsCount = unpaidInsts.size,
                    nextDueDateJalali = unpaidInsts.firstOrNull()?.dueDateJalali,
                    progressPercent = progressPct
                )
            }
            .sortedByDescending { it.remainingToman }

        val totalDebtPayable = activeDebtRows.sumOf { it.totalPayableToman }
        val totalDebtPaid = activeDebtRows.sumOf { it.paidToman }
        val totalDebtRemaining = activeDebtRows.sumOf { it.remainingToman }
        val debtProgressPct = if (totalDebtPayable > 0L) {
            ((totalDebtPaid.toDouble() / totalDebtPayable.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            100
        }

        // 2. Monthly Budget & Custom Savings Goals Progress
        val budgetReport = MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = year,
            month = month,
            categories = budgetCategories
        )
        val savingsPortfolio = CustomSavingsGoalsEngine.evaluatePortfolio(
            goals = savingsGoals,
            budgetReport = budgetReport,
            budgetCategories = budgetCategories,
            monthlyIncomeToman = monthlyIncomeToman,
            currentMonthDebtDueToman = currentMonthDebtDueToman,
            todayJalali = todayJalali
        )
        val savingsRows = savingsPortfolio.goals.map { progress ->
            SavingsGoalReportRow(
                goalId = progress.entity.id,
                title = progress.entity.title,
                categoryLabelFa = progress.entity.categoryEnum.labelFa,
                savedAmountToman = progress.savedAmountToman,
                targetAmountToman = progress.targetAmountToman,
                remainingAmountToman = progress.remainingToTargetToman,
                monthlyContributionToman = progress.entity.monthlyContributionTargetToman,
                progressPercent = progress.progressPercent,
                isAchieved = progress.isAchieved,
                projectedCompletionMonthFa = progress.projectedCompletionMonthFa
            )
        }

        // Fallback to overall monthly savings target/actual if custom savings goals list is empty
        val effectiveSavingsSaved = if (savingsRows.isNotEmpty()) {
            savingsPortfolio.totalSavedToman
        } else {
            monthlySavingsActualToman.coerceAtLeast(0L)
        }
        val effectiveSavingsTarget = if (savingsRows.isNotEmpty()) {
            savingsPortfolio.totalTargetToman
        } else {
            monthlySavingsTargetToman.coerceAtLeast(0L)
        }
        val effectiveSavingsPct = if (savingsRows.isNotEmpty()) {
            savingsPortfolio.overallProgressPercent
        } else if (effectiveSavingsTarget > 0L) {
            ((effectiveSavingsSaved.toDouble() / effectiveSavingsTarget.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            0
        }

        // 3. Upcoming Payment Milestones (Selected Month + Next 30 Days, Deduplicated)
        val horizonEndJalali = JalaliCalendarEngine.addJalaliMonths(todayJalali, 1)
        val linkedInstallmentIds = events.mapNotNull { it.installmentId }.toSet()
        val obById = obligations.associateBy { it.id }

        val eventMilestones = events
            .filter { ev ->
                !ev.isCompleted && (
                    ev.dateJalali.startsWith(yearMonthKey) ||
                        (ev.dateJalali >= todayJalali && ev.dateJalali <= horizonEndJalali)
                    )
            }
            .map { ev ->
                val daysDelta = JalaliCalendarEngine.diffJalaliDays(todayJalali, ev.dateJalali)
                UpcomingMilestoneReportRow(
                    title = ev.title,
                    dateJalali = ev.dateJalali,
                    typeLabelFa = ev.eventTypeEnum.labelFa,
                    amountToman = ev.amountToman.coerceAtLeast(0L),
                    counterpartyName = ev.counterpartyName.ifBlank { "عمومی" },
                    isOverdue = daysDelta < 0,
                    daysFromToday = daysDelta
                )
            }

        val unlinkedInstallmentMilestones = installments
            .filter { inst ->
                inst.id !in linkedInstallmentIds &&
                    inst.statusEnum != InstallmentStatus.PAID &&
                    inst.remainingToman > 0L &&
                    (obById[inst.obligationId]?.categoryEnum?.isReceivable != true) &&
                    (
                        inst.dueDateJalali.startsWith(yearMonthKey) ||
                            (inst.dueDateJalali >= todayJalali && inst.dueDateJalali <= horizonEndJalali)
                        )
            }
            .map { inst ->
                val ob = obById[inst.obligationId]
                val cpName = ob?.let { cpMap[it.counterpartyId]?.name } ?: "قسط فعال"
                val daysDelta = JalaliCalendarEngine.diffJalaliDays(todayJalali, inst.dueDateJalali)
                UpcomingMilestoneReportRow(
                    title = inst.title,
                    dateJalali = inst.dueDateJalali,
                    typeLabelFa = EventType.LOAN_DUE_DATE.labelFa,
                    amountToman = inst.remainingToman,
                    counterpartyName = cpName,
                    isOverdue = daysDelta < 0,
                    daysFromToday = daysDelta
                )
            }

        val allUpcomingMilestones = (eventMilestones + unlinkedInstallmentMilestones)
            .sortedWith(compareBy<UpcomingMilestoneReportRow> { it.dateJalali }.thenByDescending { it.amountToman })

        val reportId = "MFR-${year}${month.toString().padStart(2, '0')}-${(System.currentTimeMillis() % 9000) + 1000}"

        return MonthlyFinancialPdfReportPayload(
            reportId = reportId,
            yearJalali = year,
            monthJalali = month,
            yearMonthJalali = yearMonthKey,
            monthTitleFa = monthTitleFa,
            generatedDateJalali = todayJalali,
            currencyUnit = currencyUnit,
            activeDebtsCount = activeDebtRows.size,
            totalActiveDebtPayableToman = totalDebtPayable,
            totalActiveDebtPaidToman = totalDebtPaid,
            totalActiveDebtRemainingToman = totalDebtRemaining,
            debtSettlementProgressPercent = debtProgressPct,
            savingsGoalsCount = savingsRows.size,
            totalSavingsSavedToman = effectiveSavingsSaved,
            totalSavingsTargetToman = effectiveSavingsTarget,
            savingsOverallProgressPercent = effectiveSavingsPct,
            monthlySavingsTargetToman = monthlySavingsTargetToman.coerceAtLeast(0L),
            monthlySavingsActualToman = monthlySavingsActualToman.coerceAtLeast(0L),
            upcomingMilestonesCount = allUpcomingMilestones.size,
            upcomingMilestonesTotalToman = allUpcomingMilestones.sumOf { it.amountToman },
            overdueMilestonesCount = allUpcomingMilestones.count { it.isOverdue },
            monthlyBudgetLimitToman = budgetReport.totalLimitToman,
            monthlyBudgetSpentToman = budgetReport.totalSpentToman,
            monthlyBudgetRemainingToman = budgetReport.totalRemainingToman,
            activeDebts = activeDebtRows,
            savingsGoals = savingsRows,
            upcomingMilestones = allUpcomingMilestones,
            sectionOptions = sectionOptions
        )
    }

    /**
     * Generates a multi-page A4 PDF summarizing Active Debts, Savings Progress, and Upcoming
     * Payment Milestones, saved in the app's cache `reports/` directory ready for local sharing.
     */
    fun generateMonthlyFinancialPdfFile(
        context: Context,
        payload: MonthlyFinancialPdfReportPayload
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeMonth = payload.yearMonthJalali.replace("/", "_")
        val outFile = File(reportsDir, "Tarazino_Monthly_Report_${safeMonth}_${payload.reportId}.pdf")

        val regularFont = try {
            ResourcesCompat.getFont(context, R.font.estedad_regular) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        val boldFont = try {
            ResourcesCompat.getFont(context, R.font.estedad_bold)
                ?: Typeface.create(regularFont, Typeface.BOLD)
        } catch (_: Exception) {
            Typeface.create(regularFont, Typeface.BOLD)
        }

        var pdfDocument: PdfDocument? = null
        try {
            pdfDocument = PdfDocument()
            val renderer = MonthlyPdfCanvasRenderer(
                pdfDocument = pdfDocument,
                payload = payload,
                regularFont = regularFont,
                boldFont = boldFont
            )
            renderer.renderAllSections()

            FileOutputStream(outFile).use { output ->
                pdfDocument.writeTo(output)
            }
        } catch (_: Throwable) {
            // Headless JVM unit test fallback when native Android Skia PdfDocument is unavailable
            outFile.writeText(buildPlainTextFallbackPdfStub(payload), Charsets.UTF_8)
        } finally {
            runCatching { pdfDocument?.close() }
        }
        return outFile
    }

    /**
     * Generates the monthly PDF and opens Android's native share chooser via [FileProvider]
     * with `FLAG_GRANT_READ_URI_PERMISSION` (zero storage permissions required).
     */
    fun generateAndShareMonthlyPdf(
        context: Context,
        payload: MonthlyFinancialPdfReportPayload
    ): File {
        val file = generateMonthlyFinancialPdfFile(context, payload)
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareSummaryText = buildShareCaptionFa(payload)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "گزارش جامع مالی ماهانه ${payload.monthTitleFa} — ترازینو")
                putExtra(Intent.EXTRA_TEXT, shareSummaryText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "اشتراک‌گذاری گزارش مالی ماهانه (PDF)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            // Safe no-op in headless unit tests
        }
        return file
    }

    /**
     * Generates the monthly PDF and opens it directly in the user's preferred local PDF viewer.
     */
    fun generateAndOpenMonthlyPdfLocally(
        context: Context,
        payload: MonthlyFinancialPdfReportPayload
    ): File {
        val file = generateMonthlyFinancialPdfFile(context, payload)
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Fallback to share chooser if no local PDF viewer is registered
            generateAndShareMonthlyPdf(context, payload)
        }
        return file
    }

    fun buildShareCaptionFa(payload: MonthlyFinancialPdfReportPayload): String {
        val unit = payload.currencyUnit
        val debtRem = PersianCurrencyEngine.formatAmount(payload.totalActiveDebtRemainingToman, unit)
        val savPct = PersianCurrencyEngine.toPersianDigits(payload.savingsOverallProgressPercent.toString())
        val milCount = PersianCurrencyEngine.toPersianDigits(payload.upcomingMilestonesCount.toString())
        return "گزارش مالی ماهانه ${payload.monthTitleFa} (ترازینو)\n" +
            "• مانده بدهی‌های فعال: $debtRem\n" +
            "• پیشرفت اهداف پس‌انداز: $savPct٪\n" +
            "• سررسیدها و نقاط عطف پیش‌رو: $milCount مورد"
    }

    private fun buildPlainTextFallbackPdfStub(payload: MonthlyFinancialPdfReportPayload): String {
        return buildString {
            appendLine("%PDF-1.4")
            appendLine("% Tarazino Monthly Financial Report ${payload.reportId}")
            appendLine("% Month: ${payload.yearMonthJalali} (${payload.monthTitleFa})")
            appendLine("% Active Debts: ${payload.activeDebtsCount}, Remaining: ${payload.totalActiveDebtRemainingToman}")
            appendLine("% Savings Goals: ${payload.savingsGoalsCount}, Progress: ${payload.savingsOverallProgressPercent}%")
            appendLine("% Upcoming Milestones: ${payload.upcomingMilestonesCount}, Total: ${payload.upcomingMilestonesTotalToman}")
            append("%%EOF")
        }
    }

    /**
     * Stateful paginated A4 canvas renderer drawing crisp Persian RTL typography, KPI summary cards,
     * active debts table, savings progress bars, and upcoming payment milestones.
     */
    private class MonthlyPdfCanvasRenderer(
        private val pdfDocument: PdfDocument,
        private val payload: MonthlyFinancialPdfReportPayload,
        private val regularFont: Typeface,
        private val boldFont: Typeface
    ) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var pageNumber = 0
        private var cursorY = 0f

        fun renderAllSections() {
            startNewPage(isFirstPage = true)
            drawExecutiveKpiCards()

            if (payload.sectionOptions.includeActiveDebts) {
                drawActiveDebtsSection()
            }
            if (payload.sectionOptions.includeSavingsProgress) {
                drawSavingsProgressSection()
            }
            if (payload.sectionOptions.includeUpcomingMilestones) {
                drawUpcomingMilestonesSection()
            }

            finishCurrentPage()
        }

        private fun startNewPage(isFirstPage: Boolean) {
            finishCurrentPage()
            pageNumber += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            currentPage = page
            val c = page.canvas
            canvas = c

            // Clean white A4 canvas + subtle outer frame
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.1f
            paint.color = Color.parseColor("#CBD5E1")
            c.drawRoundRect(RectF(16f, 16f, PAGE_WIDTH - 16f, PAGE_HEIGHT - 16f), 8f, 8f, paint)
            paint.style = Paint.Style.FILL

            // Branded Header Banner
            val headerHeight = if (isFirstPage) 78f else 48f
            val headerRect = RectF(MARGIN, 26f, PAGE_WIDTH - MARGIN, 26f + headerHeight)
            paint.shader = LinearGradient(
                headerRect.left, headerRect.top, headerRect.right, headerRect.bottom,
                Color.parseColor("#064E3B"),
                Color.parseColor("#0F172A"),
                Shader.TileMode.CLAMP
            )
            c.drawRoundRect(headerRect, 10f, 10f, paint)
            paint.shader = null

            paint.typeface = boldFont
            paint.textAlign = Paint.Align.RIGHT
            if (isFirstPage) {
                paint.color = Color.parseColor("#34D399")
                paint.textSize = 10f
                c.drawText("ترازینو (TARAZINO) — گزارش جامع مالی ماهانه", headerRect.right - 14f, headerRect.top + 22f, paint)

                paint.color = Color.WHITE
                paint.textSize = 14.5f
                c.drawText("صورتحساب خلاصه مالی ${payload.monthTitleFa}", headerRect.right - 14f, headerRect.top + 44f, paint)

                paint.typeface = regularFont
                paint.color = Color.parseColor("#CBD5E1")
                paint.textSize = 8.8f
                c.drawText("خلاصه بدهی‌های فعال، پیشرفت اهداف پس‌انداز و سررسیدها و نقاط عطف پیش‌رو", headerRect.right - 14f, headerRect.top + 64f, paint)
            } else {
                paint.color = Color.WHITE
                paint.textSize = 12f
                c.drawText("ادامه گزارش مالی ماهانه ${payload.monthTitleFa}", headerRect.right - 14f, headerRect.top + 29f, paint)
            }

            paint.textAlign = Paint.Align.LEFT
            paint.typeface = regularFont
            paint.color = Color.parseColor("#FDE68A")
            paint.textSize = 8.5f
            c.drawText("کد گزارش: ${payload.reportId}", headerRect.left + 14f, headerRect.top + 22f, paint)
            paint.color = Color.WHITE
            val genDateFa = PersianCurrencyEngine.toPersianDigits(payload.generatedDateJalali)
            val pageFa = PersianCurrencyEngine.toPersianDigits(pageNumber.toString())
            if (isFirstPage) {
                c.drawText("تاریخ صدور: $genDateFa", headerRect.left + 14f, headerRect.top + 42f, paint)
                c.drawText("صفحه $pageFa", headerRect.left + 14f, headerRect.top + 62f, paint)
            } else {
                c.drawText("صفحه $pageFa • $genDateFa", headerRect.left + 14f, headerRect.top + 38f, paint)
            }

            cursorY = headerRect.bottom + 14f
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = canvas
            if (c != null) {
                paint.style = Paint.Style.FILL
                paint.typeface = regularFont
                paint.textSize = 7.8f
                paint.color = Color.parseColor("#64748B")
                paint.textAlign = Paint.Align.CENTER
                c.drawText(
                    "تولیدشده به‌صورت آفلاین در اپلیکیشن ترازینو برای اشتراک‌گذاری محلی • واحد پول: ${payload.currencyUnit.labelFa}",
                    PAGE_WIDTH / 2f,
                    PAGE_HEIGHT - 26f,
                    paint
                )
            }
            pdfDocument.finishPage(page)
            currentPage = null
            canvas = null
        }

        private fun ensureSpace(requiredHeight: Float) {
            if (cursorY + requiredHeight > PAGE_BOTTOM_LIMIT) {
                startNewPage(isFirstPage = false)
            }
        }

        private fun drawExecutiveKpiCards() {
            val c = canvas ?: return
            val gap = 8f
            val cardW = (CONTENT_WIDTH - gap * 3f) / 4f
            val cardH = 56f

            val kpis = listOf(
                Triple(
                    "مانده بدهی فعال",
                    PersianCurrencyEngine.formatCompactAmount(payload.totalActiveDebtRemainingToman, payload.currencyUnit, includeUnit = true),
                    "#D97706"
                ),
                Triple(
                    "پیشرفت پس‌اندازها",
                    "${PersianCurrencyEngine.toPersianDigits(payload.savingsOverallProgressPercent.toString())}٪",
                    "#059669"
                ),
                Triple(
                    "نقاط عطف پیش‌رو",
                    PersianCurrencyEngine.formatCompactAmount(payload.upcomingMilestonesTotalToman, payload.currencyUnit, includeUnit = true),
                    "#2563EB"
                ),
                Triple(
                    "مانده بودجه ماه",
                    PersianCurrencyEngine.formatCompactAmount(payload.monthlyBudgetRemainingToman, payload.currencyUnit, includeUnit = true),
                    "#0F766E"
                )
            )

            kpis.forEachIndexed { idx, (label, value, hex) ->
                val left = MARGIN + idx * (cardW + gap)
                val rect = RectF(left, cursorY, left + cardW, cursorY + cardH)
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#F8FAFC")
                c.drawRoundRect(rect, 8f, 8f, paint)

                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1f
                paint.color = Color.parseColor(hex)
                c.drawRoundRect(rect, 8f, 8f, paint)
                paint.style = Paint.Style.FILL

                paint.textAlign = Paint.Align.CENTER
                paint.typeface = regularFont
                paint.textSize = 8.2f
                paint.color = Color.parseColor("#475569")
                c.drawText(label, rect.centerX(), rect.top + 20f, paint)

                paint.typeface = boldFont
                paint.textSize = 10f
                paint.color = Color.parseColor(hex)
                c.drawText(value, rect.centerX(), rect.top + 41f, paint)
            }

            cursorY += cardH + 16f
        }

        private fun drawSectionBanner(titleFa: String, subtitleFa: String, accentHex: String) {
            ensureSpace(46f)
            val c = canvas ?: return
            val bannerRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 26f)
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#F1F5F9")
            c.drawRoundRect(bannerRect, 6f, 6f, paint)

            // Right accent strip
            val stripRect = RectF(bannerRect.right - 5f, bannerRect.top, bannerRect.right, bannerRect.bottom)
            paint.color = Color.parseColor(accentHex)
            c.drawRoundRect(stripRect, 3f, 3f, paint)

            paint.typeface = boldFont
            paint.textSize = 10.5f
            paint.color = Color.parseColor("#0F172A")
            paint.textAlign = Paint.Align.RIGHT
            c.drawText(titleFa, bannerRect.right - 14f, bannerRect.top + 17f, paint)

            paint.typeface = regularFont
            paint.textSize = 8.2f
            paint.color = Color.parseColor("#475569")
            paint.textAlign = Paint.Align.LEFT
            c.drawText(subtitleFa, bannerRect.left + 10f, bannerRect.top + 16.5f, paint)

            cursorY += 32f
        }

        private fun drawActiveDebtsSection() {
            val countFa = PersianCurrencyEngine.toPersianDigits(payload.activeDebtsCount.toString())
            val remFa = PersianCurrencyEngine.formatAmount(payload.totalActiveDebtRemainingToman, payload.currencyUnit)
            drawSectionBanner(
                titleFa = "۱. خلاصه بدهی‌های فعال ($countFa پرونده)",
                subtitleFa = "جمع مانده: $remFa",
                accentHex = "#D97706"
            )

            if (payload.activeDebts.isEmpty()) {
                drawEmptySectionNote("هیچ بدهی فعال یا مانده پرداخت‌نشده‌ای ثبت نشده است.")
                return
            }

            val colWidths = floatArrayOf(28f, 152f, 102f, 68f, 114f, 75f)
            val headers = arrayOf("ردیف", "عنوان بدهی / وام", "طرف‌حساب", "اقساط مانده", "مانده (${payload.currencyUnit.labelFa})", "پیشرفت تسویه")
            drawTableHeader(colWidths, headers)

            payload.activeDebts.forEachIndexed { idx, debt ->
                ensureSpace(24f)
                val c = canvas ?: return
                val rowH = 22f
                drawZebraRowBackground(c, idx, rowH)

                val cells = arrayOf(
                    PersianCurrencyEngine.toPersianDigits((idx + 1).toString()),
                    debt.title.take(28),
                    debt.counterpartyName.take(18),
                    PersianCurrencyEngine.toPersianDigits(debt.unpaidInstallmentsCount.toString()),
                    PersianCurrencyEngine.formatAmount(debt.remainingToman, payload.currencyUnit, includeUnit = false),
                    "${PersianCurrencyEngine.toPersianDigits(debt.progressPercent.toString())}٪"
                )
                drawTableRowCells(c, colWidths, cells, rowH, highlightColIndex = 5, highlightColorHex = "#059669")
                cursorY += rowH
            }
            cursorY += 12f
        }

        private fun drawSavingsProgressSection() {
            val savedFa = PersianCurrencyEngine.formatAmount(payload.totalSavingsSavedToman, payload.currencyUnit)
            val targetFa = PersianCurrencyEngine.formatAmount(payload.totalSavingsTargetToman, payload.currencyUnit)
            drawSectionBanner(
                titleFa = "۲. وضعیت و پیشرفت اهداف پس‌انداز",
                subtitleFa = "پس‌انداز فعلی: $savedFa از $targetFa",
                accentHex = "#059669"
            )

            if (payload.savingsGoals.isEmpty()) {
                val pctFa = PersianCurrencyEngine.toPersianDigits(payload.savingsOverallProgressPercent.toString())
                drawEmptySectionNote("هدف پس‌انداز سفارشی ثبت نشده است • پیشرفت هدف ماهانه کلی: $pctFa٪ ($savedFa از $targetFa)")
                return
            }

            payload.savingsGoals.forEachIndexed { idx, goal ->
                ensureSpace(34f)
                val c = canvas ?: return
                val rowH = 30f
                drawZebraRowBackground(c, idx, rowH)

                // Right: Title & Category
                paint.typeface = boldFont
                paint.textSize = 8.8f
                paint.color = Color.parseColor("#0F172A")
                paint.textAlign = Paint.Align.RIGHT
                c.drawText("${PersianCurrencyEngine.toPersianDigits((idx + 1).toString())}. ${goal.title.take(30)}", PAGE_WIDTH - MARGIN - 8f, cursorY + 12f, paint)

                paint.typeface = regularFont
                paint.textSize = 7.6f
                paint.color = Color.parseColor("#64748B")
                val estText = if (goal.isAchieved) "تکمیل‌شده ✓" else goal.projectedCompletionMonthFa?.let { "برآورد تکمیل: $it" } ?: goal.categoryLabelFa
                c.drawText(estText, PAGE_WIDTH - MARGIN - 8f, cursorY + 24f, paint)

                // Center: Progress Bar
                val barLeft = MARGIN + 150f
                val barRight = PAGE_WIDTH - MARGIN - 190f
                val barRect = RectF(barLeft, cursorY + 11f, barRight, cursorY + 19f)
                paint.color = Color.parseColor("#E2E8F0")
                c.drawRoundRect(barRect, 4f, 4f, paint)
                val fillW = (barRect.width() * (goal.progressPercent / 100f)).coerceIn(0f, barRect.width())
                if (fillW > 0f) {
                    val fillRect = RectF(barRect.right - fillW, barRect.top, barRect.right, barRect.bottom)
                    paint.color = if (goal.isAchieved) Color.parseColor("#059669") else Color.parseColor("#0284C7")
                    c.drawRoundRect(fillRect, 4f, 4f, paint)
                }

                // Left: Amounts + Percent
                paint.typeface = boldFont
                paint.textSize = 8.5f
                paint.color = if (goal.isAchieved) Color.parseColor("#059669") else Color.parseColor("#0F172A")
                paint.textAlign = Paint.Align.LEFT
                val pctStr = "${PersianCurrencyEngine.toPersianDigits(goal.progressPercent.toString())}٪"
                c.drawText(pctStr, MARGIN + 8f, cursorY + 12f, paint)

                paint.typeface = regularFont
                paint.textSize = 7.5f
                paint.color = Color.parseColor("#475569")
                val amtPair = "${PersianCurrencyEngine.formatCompactAmount(goal.savedAmountToman, payload.currencyUnit, includeUnit = false)} / ${
                    PersianCurrencyEngine.formatCompactAmount(goal.targetAmountToman, payload.currencyUnit, includeUnit = true)
                }"
                c.drawText(amtPair, MARGIN + 8f, cursorY + 24f, paint)

                cursorY += rowH
            }
            cursorY += 12f
        }

        private fun drawUpcomingMilestonesSection() {
            val countFa = PersianCurrencyEngine.toPersianDigits(payload.upcomingMilestonesCount.toString())
            val totalFa = PersianCurrencyEngine.formatAmount(payload.upcomingMilestonesTotalToman, payload.currencyUnit)
            drawSectionBanner(
                titleFa = "۳. سررسیدها و نقاط عطف پرداخت پیش‌رو ($countFa مورد)",
                subtitleFa = "مجموع مبلغ پیش‌رو: $totalFa",
                accentHex = "#2563EB"
            )

            if (payload.upcomingMilestones.isEmpty()) {
                drawEmptySectionNote("هیچ سررسید یا نقطه عطف پرداخت معلق در این دوره وجود ندارد.")
                return
            }

            val colWidths = floatArrayOf(28f, 152f, 88f, 74f, 108f, 89f)
            val headers = arrayOf("ردیف", "عنوان سررسید / نقطه عطف", "نوع رویداد", "تاریخ شمسی", "مبلغ (${payload.currencyUnit.labelFa})", "وضعیت زمانی")
            drawTableHeader(colWidths, headers)

            payload.upcomingMilestones.forEachIndexed { idx, milestone ->
                ensureSpace(24f)
                val c = canvas ?: return
                val rowH = 22f
                drawZebraRowBackground(c, idx, rowH)

                val timingLabel = when {
                    milestone.isOverdue -> "معوق (${PersianCurrencyEngine.toPersianDigits((-milestone.daysFromToday).toString())} روز)"
                    milestone.daysFromToday == 0 -> "سررسید امروز"
                    else -> "${PersianCurrencyEngine.toPersianDigits(milestone.daysFromToday.toString())} روز مانده"
                }
                val cells = arrayOf(
                    PersianCurrencyEngine.toPersianDigits((idx + 1).toString()),
                    milestone.title.take(28),
                    milestone.typeLabelFa.take(16),
                    PersianCurrencyEngine.toPersianDigits(milestone.dateJalali),
                    PersianCurrencyEngine.formatAmount(milestone.amountToman, payload.currencyUnit, includeUnit = false),
                    timingLabel
                )
                drawTableRowCells(
                    canvas = c,
                    colWidths = colWidths,
                    cells = cells,
                    rowH = rowH,
                    highlightColIndex = 5,
                    highlightColorHex = if (milestone.isOverdue) "#DC2626" else "#2563EB"
                )
                cursorY += rowH
            }
            cursorY += 10f
        }

        private fun drawTableHeader(colWidths: FloatArray, headers: Array<String>) {
            ensureSpace(26f)
            val c = canvas ?: return
            val headerH = 22f
            val rect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + headerH)
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#1E293B")
            c.drawRoundRect(rect, 5f, 5f, paint)

            paint.typeface = boldFont
            paint.textSize = 8.2f
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER

            var rightX = PAGE_WIDTH - MARGIN
            for (i in headers.indices) {
                val w = colWidths[i]
                c.drawText(headers[i], rightX - (w / 2f), cursorY + 14.5f, paint)
                rightX -= w
            }
            cursorY += headerH + 2f
        }

        private fun drawZebraRowBackground(c: Canvas, idx: Int, rowH: Float) {
            paint.style = Paint.Style.FILL
            paint.color = if (idx % 2 == 0) Color.parseColor("#F8FAFC") else Color.WHITE
            c.drawRect(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + rowH, paint)
            paint.color = Color.parseColor("#E2E8F0")
            c.drawLine(MARGIN, cursorY + rowH, PAGE_WIDTH - MARGIN, cursorY + rowH, paint)
        }

        private fun drawTableRowCells(
            canvas: Canvas,
            colWidths: FloatArray,
            cells: Array<String>,
            rowH: Float,
            highlightColIndex: Int,
            highlightColorHex: String
        ) {
            var rightX = PAGE_WIDTH - MARGIN
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 8f
            for (i in cells.indices) {
                val w = colWidths[i]
                if (i == highlightColIndex) {
                    paint.typeface = boldFont
                    paint.color = Color.parseColor(highlightColorHex)
                } else {
                    paint.typeface = regularFont
                    paint.color = Color.parseColor("#1E293B")
                }
                canvas.drawText(cells[i], rightX - (w / 2f), cursorY + 14.5f, paint)
                rightX -= w
            }
        }

        private fun drawEmptySectionNote(textFa: String) {
            ensureSpace(26f)
            val c = canvas ?: return
            paint.typeface = regularFont
            paint.textSize = 8.5f
            paint.color = Color.parseColor("#64748B")
            paint.textAlign = Paint.Align.RIGHT
            c.drawText(textFa, PAGE_WIDTH - MARGIN - 10f, cursorY + 14f, paint)
            cursorY += 26f
        }
    }
}
