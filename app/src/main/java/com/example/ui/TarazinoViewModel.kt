package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.core.SecurityVaultEngine
import com.example.data.BudgetCategoryEntity
import com.example.data.BudgetCategoryIconKey
import com.example.data.CounterpartyEntity
import com.example.data.EntityCategory
import com.example.data.EventEntity
import com.example.data.EventType
import com.example.data.FontScalePreset
import com.example.data.InstallmentEntity
import com.example.data.InstallmentStatus
import com.example.data.LedgerSubRecordEntity
import com.example.data.MonthlyMilestoneExpenseAggregate
import com.example.data.ObligationEntity
import com.example.data.RecurringBillCategory
import com.example.data.RecurringBillEntity
import com.example.data.RecurringBillingCycle
import com.example.data.SavingsGoalCategory
import com.example.data.SavingsGoalEntity
import com.example.data.TarazinoDatabase
import com.example.data.TarazinoRepository
import com.example.data.TarazinoThemeMode
import com.example.data.UserPreferencesState
import com.example.domain.CalendarHeatmapDay
import com.example.domain.DtiHealthReport
import com.example.domain.EarlyPayoffSimulationResult
import com.example.domain.EnrichedInstallmentAlert
import com.example.domain.FinancialForecastMlEngine
import com.example.domain.FinancialForecastReport
import com.example.domain.FinancialIntelligenceEngine
import com.example.domain.InstallmentScheduleEngine
import com.example.domain.MonthlyForwardLoadBar
import com.example.domain.MonthlySavingsGoalEngine
import com.example.domain.MonthlySavingsGoalSummary
import com.example.domain.ScannedContractExtraction
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.ai.FirebaseAiFinancialTipService
import com.example.domain.AiProviderMode
import com.example.domain.ConnectivityPrivacyEngine
import com.example.domain.ConnectivityPrivacyPolicy
import com.example.work.CloudBackupWorkScheduler
import com.example.domain.DailyAiFinancialTipEngine
import com.example.domain.DailyAiTipUiState
import com.example.domain.OnlineFeatureGateDecision
import com.example.domain.OnlineGateBlockReason
import com.example.domain.OnlineServiceInputsState
import com.example.domain.SpendingAndDebtSnapshot
import com.example.export.A4ReportPayload
import com.example.export.ReportExportEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TarazinoNavTab(val index: Int, val titleFa: String) {
    DASHBOARD(0, "داشبورد"),
    PORTFOLIO_TREE(1, "پوشه اقساط"),
    INTELLIGENCE(2, "هوش مالی"),
    REPORTS_SETTINGS(3, "گزارش و تنظیمات")
}

data class TreeDrillState(
    val selectedCategory: EntityCategory? = null,
    val selectedCounterpartyId: Long? = null,
    val selectedObligationId: Long? = null
)

data class WizardLaunchPreset(
    val isOpen: Boolean = false,
    val preselectedCategory: EntityCategory? = null,
    val preselectedCounterpartyId: Long? = null,
    val scannedPrefill: ScannedContractExtraction? = null
)

data class InteractiveTourStep(
    val stepIndex: Int,
    val targetTab: TarazinoNavTab,
    val targetElementId: String,
    val scrollItemIndex: Int,
    val badgeTitleFa: String,
    val headlineFa: String,
    val descriptionFa: String,
    val highlightFeaturesFa: List<String>
)

data class TarazinoUiState(
    val isLoading: Boolean = false,
    val activeTab: TarazinoNavTab = TarazinoNavTab.DASHBOARD,
    val treeDrill: TreeDrillState = TreeDrillState(),
    val wizardPreset: WizardLaunchPreset = WizardLaunchPreset(),
    val preferences: UserPreferencesState = UserPreferencesState(),
    val counterparties: List<CounterpartyEntity> = emptyList(),
    val obligations: List<ObligationEntity> = emptyList(),
    val installments: List<InstallmentEntity> = emptyList(),
    val subRecords: List<LedgerSubRecordEntity> = emptyList(),
    val events: List<EventEntity> = emptyList(),
    val monthlyMilestoneExpenses: List<MonthlyMilestoneExpenseAggregate> = emptyList(),
    val budgetCategories: List<BudgetCategoryEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val debtPayoffGoals: List<com.example.data.DebtPayoffGoalEntity> = emptyList(),
    val netWorthSnapshots: List<com.example.data.NetWorthSnapshotEntity> = emptyList(),
    val loanCategories: List<com.example.data.LoanCategoryEntity> =
        com.example.domain.LoanCustomCategoryEngine.BUILT_IN_STARTER_CATEGORIES,
    val recurringBills: List<RecurringBillEntity> = emptyList(),
    val recurringPatternReport: com.example.domain.RecurringPatternDetectionReport =
        com.example.domain.RecurringPatternDetectionReport(),
    val smartAlertQueue: List<EnrichedInstallmentAlert> = emptyList(),
    val dtiHealthReport: DtiHealthReport? = null,
    val monthlySavingsSummary: MonthlySavingsGoalSummary? = null,
    val mlForecastReport: FinancialForecastReport? = null,
    val payoffSimulation: EarlyPayoffSimulationResult? = null,
    val forward12MonthBars: List<MonthlyForwardLoadBar> = emptyList(),
    val heatmapYear: Int = 1405,
    val heatmapMonth: Int = 8,
    val heatmapDays: List<CalendarHeatmapDay> = emptyList(),
    val extraPayoffBudgetToman: Long = 3_000_000L,
    val isVaultLocked: Boolean = false,
    val isTourActive: Boolean = false,
    val currentTourStepIndex: Int = 0,
    val activeA4ReportPayload: A4ReportPayload? = null,
    val isContractScannerOpen: Boolean = false,
    val isConnectivityPrivacyOpen: Boolean = false,
    val isLoanCalculatorOpen: Boolean = false,
    val isBudgetTrackerOpen: Boolean = false,
    val isDebtStrategyCalculatorOpen: Boolean = false,
    val isCurrencyConverterOpen: Boolean = false,
    val isDebtPriorityConfigOpen: Boolean = false,
    val debtPriorityConfig: com.example.domain.DebtPriorityConfig =
        com.example.domain.DebtPriorityConfig(),
    val isTransactionTagsScreenOpen: Boolean = false,
    val transactionTagState: com.example.domain.TransactionCustomTagState =
        com.example.domain.TransactionCustomTagEngine.defaultState(),
    val manualFxRates: Map<com.example.domain.ForeignDebtCurrency, Long> =
        com.example.domain.OfflineCurrencyDebtConverterEngine.defaultManualRatesMap(),
    val recordedForeignTransactions: List<com.example.domain.RecordedForeignTransactionRecord> = emptyList(),
    val isCloudSyncRunning: Boolean = false,
    val dailySpendingSnapshot: SpendingAndDebtSnapshot? = null,
    val dailyAiTipState: DailyAiTipUiState = DailyAiTipUiState.Idle,
    val toastMessageFa: String? = null,
    val celebrationMessageFa: String? = null,
    val totalDebtPayableToman: Long = 0L,
    val totalDebtPaidToman: Long = 0L,
    val totalDebtRemainingToman: Long = 0L,
    val totalReceivableRemainingToman: Long = 0L
)

class TarazinoViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TarazinoDatabase.getInstance(application)
    private val repository = TarazinoRepository(
        context = application,
        dao = database.tarazinoDao(),
        database = database
    )

    private val _activeTab = MutableStateFlow(TarazinoNavTab.DASHBOARD)
    private val _treeDrill = MutableStateFlow(TreeDrillState())
    private val _wizardPreset = MutableStateFlow(WizardLaunchPreset())
    private val _extraPayoffBudgetToman = MutableStateFlow(3_000_000L)
    private val todayInit = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
    private val _heatmapYearMonth = MutableStateFlow(todayInit.year to todayInit.month)
    private val _isVaultLocked = MutableStateFlow(
        repository.preferencesState.value.let { it.pinHash.isNotBlank() || it.biometricEnabled }
    )
    @Volatile
    private var lastBackgroundedEpochMs: Long? = null
    private val _isTourActive = MutableStateFlow(false)
    private val _tourStepIndex = MutableStateFlow(0)
    private val _activeA4Report = MutableStateFlow<A4ReportPayload?>(null)
    private val _isContractScannerOpen = MutableStateFlow(false)
    private val _isConnectivityPrivacyOpen = MutableStateFlow(false)
    private val _isLoanCalculatorOpen = MutableStateFlow(false)
    private val _isBudgetTrackerOpen = MutableStateFlow(false)
    private val _isDebtStrategyCalculatorOpen = MutableStateFlow(false)
    private val _isCurrencyConverterOpen = MutableStateFlow(false)
    private val _isDebtPriorityConfigOpen = MutableStateFlow(false)
    private val _isTransactionTagsScreenOpen = MutableStateFlow(false)
    private val _isCloudSyncRunning = MutableStateFlow(false)
    private val _dailyAiTipState = MutableStateFlow<DailyAiTipUiState>(DailyAiTipUiState.Idle)
    private val _toastMessage = MutableStateFlow<String?>(null)
    private val _celebrationMessage = MutableStateFlow<String?>(null)

    private val aiFinancialTipService by lazy { FirebaseAiFinancialTipService() }
    private var dailyAiTipJob: Job? = null
    private var cloudSyncObserverJob: Job? = null

    val guidedTourSteps: List<InteractiveTourStep> = listOf(
        InteractiveTourStep(
            stepIndex = 0,
            targetTab = TarazinoNavTab.DASHBOARD,
            targetElementId = "top_bar_controls",
            scrollItemIndex = 0,
            badgeTitleFa = "گام ۱ از ۹ — نوار ابزار سریع بالا",
            headlineFa = "تغییر آنی تومان/ریال، مخفی‌سازی ارقام و قفل امنیتی",
            descriptionFa = "از دکمه‌های بالای صفحه می‌توانید در هر لحظه واحد پول را بین تومان و ریال تغییر دهید، مبالغ را در محیط عمومی مخفی کنید یا برنامه را قفل نمایید.",
            highlightFeaturesFa = listOf(
                "سوئیچ آنی تومان و ریال در کل صفحات و گزارش‌ها",
                "دکمه چشم برای مخفی‌سازی فوری مبالغ در حضور دیگران"
            )
        ),
        InteractiveTourStep(
            stepIndex = 1,
            targetTab = TarazinoNavTab.DASHBOARD,
            targetElementId = "dashboard_monthly_summary",
            scrollItemIndex = 0,
            badgeTitleFa = "گام ۲ از ۹ — کارت فرماندهی وضعیت ماه",
            headlineFa = "خلاصه وضعیت ماه جاری، ثبت قسط جدید و چاپ A4",
            descriptionFa = "در این کارت درصد پیشرفت تسویه کل، اقساط مانده ماه جاری و دو دکمه اصلی «ثبت قسط / خرید جدید» و «گزارش A4 و اکسل» همیشه در دسترس شماست.",
            highlightFeaturesFa = listOf(
                "حلقه گرافیکی درصد تسویه کل تعهدات",
                "باز کردن ویزارد ۳ مرحله‌ای ثبت قسط با یک کلیک"
            )
        ),
        InteractiveTourStep(
            stepIndex = 2,
            targetTab = TarazinoNavTab.DASHBOARD,
            targetElementId = "dashboard_category_donut",
            scrollItemIndex = 4,
            badgeTitleFa = "گام ۳ از ۹ — نمودار حلقه‌ای سهم هر دسته",
            headlineFa = "مشاهده سهم هر دسته و ورود مستقیم به پوشه اسنپ‌پی/دیجی‌پی",
            descriptionFa = "این نمودار سهم هر دسته (خرید اقساطی، بانک‌ها، صندوق‌ها و اشخاص) را نشان می‌دهد. با لمس هر دسته یا میانبرهای پایین آن، مستقیم وارد پوشه آن می‌شوید.",
            highlightFeaturesFa = listOf(
                "تفکیک رنگی سهم هر دسته از بدهی‌های فعال",
                "چیپ‌های میانبر برای ورود مستقیم به اسنپ‌پی، دیجی‌پی، بانک مهر و..."
            )
        ),
        InteractiveTourStep(
            stepIndex = 3,
            targetTab = TarazinoNavTab.DASHBOARD,
            targetElementId = "dashboard_urgent_alerts",
            scrollItemIndex = 5,
            badgeTitleFa = "گام ۴ از ۹ — ۳ سررسید فوری و پرداخت تک‌کلیکی",
            headlineFa = "تسویه سریع نزدیک‌ترین اقساط بدون شلوغی صفحه",
            descriptionFa = "مهم‌ترین اقساط نزدیک یا معوقه در این بخش نمایش داده می‌شوند تا با یک کلیک «ثبت پرداخت سریع» یا «یادآوری فردا» را انجام دهید.",
            highlightFeaturesFa = listOf(
                "اولویت‌بندی هوشمند بر اساس فوریت سررسید و چک صیادی",
                "دکمه مشاهده همه سررسیدها برای فیلتر کامل هشدارها"
            )
        ),
        InteractiveTourStep(
            stepIndex = 4,
            targetTab = TarazinoNavTab.PORTFOLIO_TREE,
            targetElementId = "tree_command_bar",
            scrollItemIndex = 0,
            badgeTitleFa = "گام ۵ از ۹ — مدیریت درختی، جستجو و فیلتر هوشمند",
            headlineFa = "ثبت قسط مرحله‌ای، جستجوی آنی و مرتب‌سازی اقساط",
            descriptionFa = "در تب «پوشه اقساط» می‌توانید با دکمه «ثبت قسط جدید» تک‌تک اقساط را به صورت تفکیک‌شده وارد کنید یا اقساط را بر اساس مبلغ و فوریت مرتب نمایید.",
            highlightFeaturesFa = listOf(
                "ویزارد ۳ مرحله‌ای با جدول قابل ویرایش برای مبلغ و تاریخ تک‌تک قسط‌ها",
                "فیلتر و مرتب‌سازی هوشمند بر اساس فوری‌ترین سررسید یا بیشترین مبلغ"
            )
        ),
        InteractiveTourStep(
            stepIndex = 5,
            targetTab = TarazinoNavTab.PORTFOLIO_TREE,
            targetElementId = "tree_parent_category_bnpl",
            scrollItemIndex = 2,
            badgeTitleFa = "گام ۶ از ۹ — پوشه‌های درختی طرف پرداخت",
            headlineFa = "ساختار درختی: دسته اصلی ← اسنپ‌پی / دیجی‌پی ← تسویه گروهی",
            descriptionFa = "با باز کردن هر پوشه یا لمس چیپ زیرمجموعه (مثل اسنپ‌پی یا دیجی‌پی)، لیست خریدها و جدول اقساط آن باز شده و می‌توانید چند قسط را یکجا تسویه کنید.",
            highlightFeaturesFa = listOf(
                "ویرایش سریع پرونده وام/خرید و افزودن زیرمجموعه جدید در هر دسته",
                "امکان انتخاب چند قسط با هم و تسویه گروهی یکجا"
            )
        ),
        InteractiveTourStep(
            stepIndex = 6,
            targetTab = TarazinoNavTab.INTELLIGENCE,
            targetElementId = "intel_budget_planner",
            scrollItemIndex = 0,
            badgeTitleFa = "گام ۷ از ۹ — برنامه‌ریزی بودجه ماهانه و سقف قسط جدید",
            headlineFa = "محاسبه هوشمند «سقف مجاز اقساط جدید» در ماه",
            descriptionFa = "در تب «هوش مالی»، با تنظیم درآمد ماهانه و درصد هزینه‌های ضروری زندگی، ترازینو دقیقاً محاسبه می‌کند چقدر ظرفیت امن برای اضافه کردن قسط جدید دارید.",
            highlightFeaturesFa = listOf(
                "نمایش سقف مجاز تعهد جدید بر اساس درآمد و هزینه‌های زندگی",
                "تحلیل دهه‌های اوج فشار مالی ماه (دهه اول، دوم و سوم)"
            )
        ),
        InteractiveTourStep(
            stepIndex = 7,
            targetTab = TarazinoNavTab.INTELLIGENCE,
            targetElementId = "intel_payoff_simulator",
            scrollItemIndex = 3,
            badgeTitleFa = "گام ۸ از ۹ — شبیه‌ساز تسویه زودهنگام بدهی‌ها",
            headlineFa = "مقایسه استراتژی بهمن و گلوله برفی برای آزادی مالی",
            descriptionFa = "با اسلایدر بودجه مازاد ماهانه ببینید چند ماه زودتر و در چه تاریخ شمسی دقیق از تمام بدهی‌ها رها می‌شوید.",
            highlightFeaturesFa = listOf(
                "سوییچر متقارن استراتژی بهمن (حداقل ریسک) و گلوله برفی (حذف سریع خرده‌بدهی)",
                "تقویم حرارتی ۳۰/۳۱ روزه ماه شمسی"
            )
        ),
        InteractiveTourStep(
            stepIndex = 8,
            targetTab = TarazinoNavTab.REPORTS_SETTINGS,
            targetElementId = "reports_a4_export_studio",
            scrollItemIndex = 0,
            badgeTitleFa = PersianCurrencyEngine.formatRtlBidiSafe("گام ۹ از ۹ — استودیو چاپ A4، اکسل و امنیت"),
            headlineFa = PersianCurrencyEngine.formatRtlBidiSafe("گزارش رسمی A4 رنگی، اکسل راست‌به‌چپ و شخصی‌سازی"),
            descriptionFa = PersianCurrencyEngine.formatRtlBidiSafe("در تب پایانی می‌توانید پیش‌نمایش برگه A4 رنگی را ببینید و چاپ کنید، خروجی اکسل بگیرید، پوسته روشن/تیره و قفل پین/بیومتریک را تنظیم نمایید."),
            highlightFeaturesFa = listOf(
                PersianCurrencyEngine.formatRtlBidiSafe("دکمه‌های مجزا برای پیش‌نمایش A4، فایل PDF، اکسل (.xls) و CSV"),
                PersianCurrencyEngine.formatRtlBidiSafe("پاکسازی کامل داده‌ها برای شروع از صفر یا پشتیبان‌گیری کامل JSON")
            )
        )
    )

    private data class CoreDataBundle(
        val counterparties: List<CounterpartyEntity>,
        val obligations: List<ObligationEntity>,
        val installments: List<InstallmentEntity>,
        val subRecords: List<LedgerSubRecordEntity>,
        val preferences: UserPreferencesState
    )

    private data class UiOverlayBundle(
        val activeTab: TarazinoNavTab,
        val treeDrill: TreeDrillState,
        val wizardPreset: WizardLaunchPreset,
        val extraBudget: Long,
        val heatmapYm: Pair<Int, Int>,
        val isLocked: Boolean,
        val isTourActive: Boolean,
        val tourStep: Int,
        val activeReport: A4ReportPayload?,
        val toast: String?,
        val celebration: String?,
        val isScannerOpen: Boolean,
        val isConnectivityPrivacyOpen: Boolean,
        val isLoanCalculatorOpen: Boolean,
        val isBudgetTrackerOpen: Boolean,
        val isDebtStrategyCalculatorOpen: Boolean,
        val isCurrencyConverterOpen: Boolean,
        val isDebtPriorityConfigOpen: Boolean,
        val debtPriorityConfig: com.example.domain.DebtPriorityConfig,
        val isTransactionTagsScreenOpen: Boolean,
        val transactionTagState: com.example.domain.TransactionCustomTagState,
        val manualFxRates: Map<com.example.domain.ForeignDebtCurrency, Long>,
        val recordedForeignTransactions: List<com.example.domain.RecordedForeignTransactionRecord>,
        val isCloudSyncRunning: Boolean,
        val dailyAiTipState: DailyAiTipUiState
    )

    private val coreDataFlow = combine(
        repository.counterpartiesFlow,
        repository.obligationsFlow,
        repository.installmentsFlow,
        repository.subRecordsFlow,
        repository.preferencesState
    ) { cp, ob, inst, sub, prefs ->
        CoreDataBundle(cp, ob, inst, sub, prefs)
    }

    private data class OverlayFlagsGroup(
        val isConnectivityPrivacyOpen: Boolean,
        val isLoanCalculatorOpen: Boolean,
        val isBudgetTrackerOpen: Boolean,
        val isDebtStrategyCalculatorOpen: Boolean,
        val isCurrencyConverterOpen: Boolean,
        val isDebtPriorityConfigOpen: Boolean,
        val debtPriorityConfig: com.example.domain.DebtPriorityConfig,
        val isTransactionTagsScreenOpen: Boolean,
        val transactionTagState: com.example.domain.TransactionCustomTagState,
        val manualFxRates: Map<com.example.domain.ForeignDebtCurrency, Long>,
        val recordedForeignTransactions: List<com.example.domain.RecordedForeignTransactionRecord>,
        val isCloudSyncRunning: Boolean,
        val dailyAiTipState: DailyAiTipUiState
    )

    private val fxToolOverlayFlow = combine(
        _isCurrencyConverterOpen,
        repository.manualFxRatesState,
        repository.foreignTransactionsState
    ) { isOpen, rates, txs -> Triple(isOpen, rates, txs) }

    private val debtPriorityOverlayFlow = combine(
        _isDebtPriorityConfigOpen,
        repository.debtPriorityConfigState,
        _isTransactionTagsScreenOpen,
        repository.transactionTagState
    ) { prioOpen, prioConfig, tagsOpen, tagState ->
        Pair(prioOpen to prioConfig, tagsOpen to tagState)
    }

    private val uiOverlayFlow = combine(
        combine(_activeTab, _treeDrill, _wizardPreset) { t, d, w -> Triple(t, d, w) },
        combine(_extraPayoffBudgetToman, _heatmapYearMonth, _isVaultLocked) { b, ym, l -> Triple(b, ym, l) },
        combine(_isTourActive, _tourStepIndex, _activeA4Report) { tour, step, rep -> Triple(tour, step, rep) },
        combine(_toastMessage, _celebrationMessage, _isContractScannerOpen) { tst, cel, scan -> Triple(tst, cel, scan) },
        combine(
            combine(_isConnectivityPrivacyOpen, debtPriorityOverlayFlow) { conn, prioAndTags -> conn to prioAndTags },
            combine(_isLoanCalculatorOpen, _isDebtStrategyCalculatorOpen) { loan, debt -> loan to debt },
            combine(_isBudgetTrackerOpen, fxToolOverlayFlow) { budgetOpen, fxTriple -> budgetOpen to fxTriple },
            _isCloudSyncRunning,
            _dailyAiTipState
        ) { connAndPrio, calcPair, budgetAndFx, syncBusy, aiTip ->
            val prioPair = connAndPrio.second.first
            val tagsPair = connAndPrio.second.second
            OverlayFlagsGroup(
                isConnectivityPrivacyOpen = connAndPrio.first,
                isLoanCalculatorOpen = calcPair.first,
                isBudgetTrackerOpen = budgetAndFx.first,
                isDebtStrategyCalculatorOpen = calcPair.second,
                isCurrencyConverterOpen = budgetAndFx.second.first,
                isDebtPriorityConfigOpen = prioPair.first,
                debtPriorityConfig = prioPair.second,
                isTransactionTagsScreenOpen = tagsPair.first,
                transactionTagState = tagsPair.second,
                manualFxRates = budgetAndFx.second.second,
                recordedForeignTransactions = budgetAndFx.second.third,
                isCloudSyncRunning = syncBusy,
                dailyAiTipState = aiTip
            )
        }
    ) { g1, g2, g3, g4, g5 ->
        UiOverlayBundle(
            activeTab = g1.first,
            treeDrill = g1.second,
            wizardPreset = g1.third,
            extraBudget = g2.first,
            heatmapYm = g2.second,
            isLocked = g2.third,
            isTourActive = g3.first,
            tourStep = g3.second,
            activeReport = g3.third,
            toast = g4.first,
            celebration = g4.second,
            isScannerOpen = g4.third,
            isConnectivityPrivacyOpen = g5.isConnectivityPrivacyOpen,
            isLoanCalculatorOpen = g5.isLoanCalculatorOpen,
            isBudgetTrackerOpen = g5.isBudgetTrackerOpen,
            isDebtStrategyCalculatorOpen = g5.isDebtStrategyCalculatorOpen,
            isCurrencyConverterOpen = g5.isCurrencyConverterOpen,
            isDebtPriorityConfigOpen = g5.isDebtPriorityConfigOpen,
            debtPriorityConfig = g5.debtPriorityConfig,
            isTransactionTagsScreenOpen = g5.isTransactionTagsScreenOpen,
            transactionTagState = g5.transactionTagState,
            manualFxRates = g5.manualFxRates,
            recordedForeignTransactions = g5.recordedForeignTransactions,
            isCloudSyncRunning = g5.isCloudSyncRunning,
            dailyAiTipState = g5.dailyAiTipState
        )
    }

    private data class CoreAnalyticsBundle(
        val core: CoreDataBundle,
        val alerts: List<EnrichedInstallmentAlert>,
        val dtiReport: DtiHealthReport,
        val savingsSummary: MonthlySavingsGoalSummary,
        val mlForecast: FinancialForecastReport,
        val forwardBars: List<MonthlyForwardLoadBar>,
        val spendingSnapshot: SpendingAndDebtSnapshot,
        val totalDebtPayableToman: Long,
        val totalDebtPaidToman: Long,
        val totalDebtRemainingToman: Long,
        val totalReceivableRemainingToman: Long
    )

    private val coreAnalyticsFlow = coreDataFlow.map { core ->
        val today = JalaliCalendarEngine.todayJalali()
        val alerts = FinancialIntelligenceEngine.buildSmartAlertQueue(
            installments = core.installments,
            obligations = core.obligations,
            counterparties = core.counterparties,
            todayJalali = today,
            alertAdvanceDays = core.preferences.alertAdvanceDays
        )
        val dtiReport = FinancialIntelligenceEngine.analyzeDtiAndCashflowHealth(
            installments = core.installments,
            obligations = core.obligations,
            monthlyIncomeToman = core.preferences.monthlyIncomeToman,
            todayJalali = today,
            livingExpensePercent = core.preferences.livingExpensePercent
        )
        val savingsSummary = MonthlySavingsGoalEngine.evaluateMonthlySavingsGoal(
            goalTitleFa = core.preferences.monthlySavingsGoalTitle,
            targetAmountToman = core.preferences.monthlySavingsTargetToman,
            savedAmountToman = core.preferences.monthlySavingsSavedToman,
            monthlyIncomeToman = core.preferences.monthlyIncomeToman,
            livingExpensePercent = core.preferences.livingExpensePercent,
            currentMonthDebtDueToman = dtiReport.currentMonthDebtDueToman,
            todayJalali = today
        )
        val mlForecast = FinancialForecastMlEngine.generateForecast(
            installments = core.installments,
            obligations = core.obligations,
            monthlyIncomeToman = core.preferences.monthlyIncomeToman,
            livingExpensePercent = core.preferences.livingExpensePercent,
            todayJalali = today
        )
        val forwardBars = FinancialIntelligenceEngine.build12MonthForwardLoad(
            installments = core.installments,
            obligations = core.obligations,
            todayJalali = today
        )
        val spendingSnapshot = DailyAiFinancialTipEngine.buildSnapshot(
            obligations = core.obligations,
            installments = core.installments,
            counterparties = core.counterparties,
            subRecords = core.subRecords,
            recurringItems = repository.loadRecurringCashflowItems(),
            dtiReport = dtiReport,
            savingsSummary = savingsSummary,
            preferences = core.preferences,
            todayJalali = today
        )

        val debtObIds = HashSet<Long>(core.obligations.size)
        val recObIds = HashSet<Long>(core.obligations.size)
        for (ob in core.obligations) {
            if (ob.categoryEnum.isReceivable) recObIds.add(ob.id) else debtObIds.add(ob.id)
        }
        var totalDebtPayable = 0L
        var totalDebtPaid = 0L
        var totalDebtRemaining = 0L
        var totalReceivableRemaining = 0L
        for (inst in core.installments) {
            if (inst.obligationId in debtObIds) {
                totalDebtPayable += inst.effectiveTotalToman
                totalDebtPaid += inst.paidAmountToman
                totalDebtRemaining += inst.remainingToman
            } else if (inst.obligationId in recObIds) {
                totalReceivableRemaining += inst.remainingToman
            }
        }

        CoreAnalyticsBundle(
            core = core,
            alerts = alerts,
            dtiReport = dtiReport,
            savingsSummary = savingsSummary,
            mlForecast = mlForecast,
            forwardBars = forwardBars,
            spendingSnapshot = spendingSnapshot,
            totalDebtPayableToman = totalDebtPayable,
            totalDebtPaidToman = totalDebtPaid,
            totalDebtRemainingToman = totalDebtRemaining,
            totalReceivableRemainingToman = totalReceivableRemaining
        )
    }.flowOn(Dispatchers.Default)

    private val payoffSimFlow = combine(coreDataFlow, _extraPayoffBudgetToman) { core, extraBudget ->
        val today = JalaliCalendarEngine.todayJalali()
        FinancialIntelligenceEngine.simulateEarlyPayoffStrategies(
            obligations = core.obligations,
            installments = core.installments,
            counterparties = core.counterparties,
            extraMonthlyBudgetToman = extraBudget,
            todayJalali = today
        )
    }.flowOn(Dispatchers.Default)

    private val heatmapFlow = combine(coreDataFlow, _heatmapYearMonth) { core, ym ->
        val today = JalaliCalendarEngine.todayJalali()
        FinancialIntelligenceEngine.buildMonthlyCalendarHeatmap(
            year = ym.first,
            month = ym.second,
            installments = core.installments,
            obligations = core.obligations,
            counterparties = core.counterparties,
            todayJalali = today
        )
    }.flowOn(Dispatchers.Default)

    private data class EventsBudgetSavingsGroup(
        val events: List<EventEntity>,
        val monthlyMilestoneExpenses: List<MonthlyMilestoneExpenseAggregate>,
        val budgetCategories: List<BudgetCategoryEntity>,
        val savingsGoals: List<SavingsGoalEntity>,
        val recurringBills: List<RecurringBillEntity>
    )

    private val eventsAndTrendsFlow = combine(
        repository.eventsFlow,
        repository.monthlyMilestoneExpenseTrendsFlow,
        repository.budgetCategoriesFlow,
        repository.savingsGoalsFlow,
        repository.recurringBillsFlow
    ) { events, monthlyTrends, budgetCategories, savingsGoals, recurringBills ->
        EventsBudgetSavingsGroup(events, monthlyTrends, budgetCategories, savingsGoals, recurringBills)
    }

    private val recurringPatternReportFlow = combine(
        coreDataFlow,
        eventsAndTrendsFlow,
        repository.foreignTransactionsState,
        repository.dismissedRecurringPatternKeysState
    ) { core, eventsGroup, foreignTxs, dismissedKeys ->
        com.example.domain.RecurringTransactionPatternDetectionEngine.detectRecurringPatterns(
            obligations = core.obligations,
            installments = core.installments,
            subRecords = core.subRecords,
            events = eventsGroup.events,
            budgetCategories = eventsGroup.budgetCategories,
            existingRecurringBills = eventsGroup.recurringBills,
            counterparties = core.counterparties,
            foreignTransactions = foreignTxs,
            dismissedPatternKeys = dismissedKeys,
            todayJalali = JalaliCalendarEngine.todayJalali()
        )
    }.flowOn(Dispatchers.Default)

    private val extraDataTablesFlow = combine(
        repository.debtPayoffGoalsFlow,
        repository.netWorthSnapshotsFlow,
        repository.loanCategoriesFlow
    ) { debtPayoffGoals, netWorthSnapshots, loanCategories ->
        Triple(debtPayoffGoals, netWorthSnapshots, loanCategories)
    }

    private val eventsAndPatternsFlow = combine(
        eventsAndTrendsFlow,
        recurringPatternReportFlow,
        extraDataTablesFlow
    ) { eventsGroup, patternReport, extraTables ->
        Triple(eventsGroup, patternReport, extraTables)
    }

    val uiState: StateFlow<TarazinoUiState> = combine(
        coreAnalyticsFlow,
        payoffSimFlow,
        heatmapFlow,
        eventsAndPatternsFlow,
        uiOverlayFlow
    ) { analytics, simResult, heatmapDays, eventsAndPatterns, over ->
        val core = analytics.core
        val eventsGroup = eventsAndPatterns.first
        val patternReport = eventsAndPatterns.second
        val (debtPayoffGoals, netWorthSnapshots, loanCategories) = eventsAndPatterns.third
        TarazinoUiState(
            isLoading = false,
            activeTab = over.activeTab,
            treeDrill = over.treeDrill,
            wizardPreset = over.wizardPreset,
            preferences = core.preferences,
            counterparties = core.counterparties,
            obligations = core.obligations,
            installments = core.installments,
            subRecords = core.subRecords,
            events = eventsGroup.events,
            monthlyMilestoneExpenses = eventsGroup.monthlyMilestoneExpenses,
            budgetCategories = eventsGroup.budgetCategories,
            savingsGoals = eventsGroup.savingsGoals,
            debtPayoffGoals = debtPayoffGoals,
            netWorthSnapshots = netWorthSnapshots,
            loanCategories = loanCategories,
            recurringBills = eventsGroup.recurringBills,
            recurringPatternReport = patternReport,
            smartAlertQueue = analytics.alerts,
            dtiHealthReport = analytics.dtiReport,
            monthlySavingsSummary = analytics.savingsSummary,
            mlForecastReport = analytics.mlForecast,
            payoffSimulation = simResult,
            forward12MonthBars = analytics.forwardBars,
            heatmapYear = over.heatmapYm.first,
            heatmapMonth = over.heatmapYm.second,
            heatmapDays = heatmapDays,
            extraPayoffBudgetToman = over.extraBudget,
            isVaultLocked = over.isLocked,
            isTourActive = over.isTourActive,
            currentTourStepIndex = over.tourStep,
            activeA4ReportPayload = over.activeReport,
            isContractScannerOpen = over.isScannerOpen,
            isConnectivityPrivacyOpen = over.isConnectivityPrivacyOpen,
            isLoanCalculatorOpen = over.isLoanCalculatorOpen,
            isBudgetTrackerOpen = over.isBudgetTrackerOpen,
            isDebtStrategyCalculatorOpen = over.isDebtStrategyCalculatorOpen,
            isCurrencyConverterOpen = over.isCurrencyConverterOpen,
            isDebtPriorityConfigOpen = over.isDebtPriorityConfigOpen,
            debtPriorityConfig = over.debtPriorityConfig,
            isTransactionTagsScreenOpen = over.isTransactionTagsScreenOpen,
            transactionTagState = over.transactionTagState,
            manualFxRates = over.manualFxRates,
            recordedForeignTransactions = over.recordedForeignTransactions,
            isCloudSyncRunning = over.isCloudSyncRunning,
            dailySpendingSnapshot = analytics.spendingSnapshot,
            dailyAiTipState = over.dailyAiTipState,
            toastMessageFa = over.toast,
            celebrationMessageFa = over.celebration,
            totalDebtPayableToman = analytics.totalDebtPayableToman,
            totalDebtPaidToman = analytics.totalDebtPaidToman,
            totalDebtRemainingToman = analytics.totalDebtRemainingToman,
            totalReceivableRemainingToman = analytics.totalReceivableRemainingToman
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TarazinoUiState(
            isLoading = true,
            isVaultLocked = _isVaultLocked.value
        )
    )

    val debtAchievementReport: StateFlow<com.example.domain.DebtAchievementProgressReport> = combine(
        repository.obligationsFlow,
        repository.installmentsFlow,
        repository.achievementUnlockedDatesState
    ) { obligations, installments, unlockedDates ->
        com.example.domain.DebtAchievementBadgeEngine.evaluateProgress(
            obligations = obligations,
            installments = installments,
            unlockedDatesByBadgeId = unlockedDates,
            todayJalali = JalaliCalendarEngine.todayJalali()
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.example.domain.DebtAchievementProgressReport()
    )

    private val _pendingAchievementCelebration =
        MutableStateFlow<com.example.domain.DebtAchievementBadgeItem?>(null)
    val pendingAchievementCelebration: StateFlow<com.example.domain.DebtAchievementBadgeItem?> =
        _pendingAchievementCelebration.asStateFlow()

    fun dismissAchievementCelebration() {
        val current = _pendingAchievementCelebration.value ?: return
        repository.acknowledgeAchievementBadges(listOf(current.definition.id))
        val remaining = com.example.domain.DebtAchievementBadgeEngine.detectNewlyUnlockedBadges(
            report = debtAchievementReport.value,
            acknowledgedBadgeIds = repository.achievementAcknowledgedIdsState.value
        )
        _pendingAchievementCelebration.value = remaining.firstOrNull()
    }

    fun acknowledgeAllPendingAchievements() {
        val unlockedIds = debtAchievementReport.value.badges
            .filter { it.isUnlocked }
            .map { it.definition.id }
        repository.acknowledgeAchievementBadges(unlockedIds)
        _pendingAchievementCelebration.value = null
    }

    init {
        viewModelScope.launch {
            repository.ensureSeedDataLoadedIfFirstLaunch()
            val prefs = repository.preferencesState.value
            if (prefs.pinHash.isNotBlank() || prefs.biometricEnabled) {
                _isVaultLocked.value = true
            }
            if (!prefs.hasCompletedGuidedTour) {
                startGuidedTour()
            }
            // Wait for initial database emission before evaluating AI Financial Tip under Connectivity & Privacy policy
            coreDataFlow.first()
            val policy = repository.preferencesState.value.connectivityPrivacy
            val today = JalaliCalendarEngine.todayJalali()
            if (!ConnectivityPrivacyEngine.effectiveAiTipsEnabled(policy)) {
                val gate = ConnectivityPrivacyEngine.evaluateAiTipAccess(
                    policy = policy,
                    isNetworkAvailable = true,
                    isWifiConnected = true,
                    todayJalali = today
                )
                val reason = (gate as? OnlineFeatureGateDecision.Blocked)?.messageFa
                    ?: "حالت آفلاین فعال است. برای دریافت نکته مالی هوشمند، دسترسی آنلاین را در تنظیمات «اتصال و حریم خصوصی» فعال کنید."
                _dailyAiTipState.value = DailyAiTipUiState.OfflineDisabled(reason)
            } else {
                val cached = repository.loadCachedDailyAiTip()
                if (DailyAiFinancialTipEngine.isCacheValidForToday(cached, today) && cached != null) {
                    _dailyAiTipState.value = DailyAiTipUiState.Success(
                        tip = cached,
                        isCachedFromToday = true
                    )
                } else if (policy.autoRefreshAiTipOnLaunch) {
                    refreshDailyAiFinancialTip(forceRefresh = false)
                } else {
                    _dailyAiTipState.value = DailyAiTipUiState.Idle
                }
            }
        }

        // Observe real debt payoff progress to record unlock dates and celebrate newly crossed milestones
        viewModelScope.launch {
            debtAchievementReport.collect { report ->
                if (!report.hasActiveDebtPortfolio) return@collect
                val unlockedIds = report.badges.filter { it.isUnlocked }.map { it.definition.id }
                val today = JalaliCalendarEngine.todayJalali()
                if (!repository.hasInitializedAchievementBaseline()) {
                    repository.recordUnlockedAchievementBadges(
                        badgeIds = unlockedIds,
                        unlockedDateJalali = today,
                        alsoAcknowledge = true
                    )
                    repository.markAchievementBaselineInitialized()
                    return@collect
                }
                if (unlockedIds.isNotEmpty()) {
                    repository.recordUnlockedAchievementBadges(
                        badgeIds = unlockedIds,
                        unlockedDateJalali = today,
                        alsoAcknowledge = false
                    )
                    val newlyUnlocked = com.example.domain.DebtAchievementBadgeEngine.detectNewlyUnlockedBadges(
                        report = report,
                        acknowledgedBadgeIds = repository.achievementAcknowledgedIdsState.value
                    )
                    if (newlyUnlocked.isNotEmpty() && _pendingAchievementCelebration.value == null) {
                        _pendingAchievementCelebration.value = newlyUnlocked.first()
                    }
                }
            }
        }
    }

    private fun readDeviceNetworkState(): Pair<Boolean, Boolean> {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false to false
        val activeNetwork = cm.activeNetwork ?: return false to false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false to false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        return hasInternet to isWifi
    }

    /**
     * Generates or loads today's personalized AI Daily Financial Tip via Firebase AI Logic (Gemini),
     * strictly respecting the user's Connectivity & Privacy toggles, Wi-Fi-only rule, daily quota
     * threshold, and payload anonymization permission.
     */
    fun refreshDailyAiFinancialTip(forceRefresh: Boolean = false) {
        val today = JalaliCalendarEngine.todayJalali()
        val currentPrefs = repository.preferencesState.value
        val policy = currentPrefs.connectivityPrivacy
        val onlineInputs = currentPrefs.onlineInputs

        // Gate 1: Strict offline / disabled feature enforcement (zero network traffic!)
        if (!ConnectivityPrivacyEngine.effectiveAiTipsEnabled(policy)) {
            val gate = ConnectivityPrivacyEngine.evaluateAiTipAccess(
                policy = policy,
                isNetworkAvailable = true,
                isWifiConnected = true,
                todayJalali = today,
                inputs = onlineInputs
            )
            val reason = (gate as? OnlineFeatureGateDecision.Blocked)?.messageFa
                ?: "دسترسی آنلاین در تنظیمات «اتصال و حریم خصوصی» غیرفعال است."
            _dailyAiTipState.value = DailyAiTipUiState.OfflineDisabled(reason)
            if (forceRefresh) {
                showToast(reason)
            }
            return
        }

        if (!forceRefresh) {
            val cached = repository.loadCachedDailyAiTip()
            if (DailyAiFinancialTipEngine.isCacheValidForToday(cached, today) && cached != null) {
                _dailyAiTipState.value = DailyAiTipUiState.Success(
                    tip = cached,
                    isCachedFromToday = true
                )
                return
            }
        }

        // Gate 2: Required user inputs, network availability, Wi-Fi-only threshold, and daily AI quota
        val (hasNetwork, isWifi) = readDeviceNetworkState()
        when (
            val gateDecision = ConnectivityPrivacyEngine.evaluateAiTipAccess(
                policy = policy,
                isNetworkAvailable = hasNetwork,
                isWifiConnected = isWifi,
                todayJalali = today,
                inputs = onlineInputs
            )
        ) {
            is OnlineFeatureGateDecision.Blocked -> {
                if (
                    gateDecision.reason == OnlineGateBlockReason.MASTER_OFFLINE_LOCKED ||
                    gateDecision.reason == OnlineGateBlockReason.FEATURE_DISABLED ||
                    gateDecision.reason == OnlineGateBlockReason.MISSING_OR_INVALID_INPUTS
                ) {
                    _dailyAiTipState.value = DailyAiTipUiState.OfflineDisabled(gateDecision.messageFa)
                } else {
                    _dailyAiTipState.value = DailyAiTipUiState.Error(gateDecision.messageFa)
                }
                if (forceRefresh) {
                    showToast(gateDecision.messageFa)
                }
                return
            }

            is OnlineFeatureGateDecision.Allowed -> Unit
        }

        dailyAiTipJob?.cancel()
        dailyAiTipJob = viewModelScope.launch {
            _dailyAiTipState.value = DailyAiTipUiState.Loading
            try {
                val core = coreDataFlow.first()
                val activePolicy = core.preferences.connectivityPrivacy
                val dtiReport = FinancialIntelligenceEngine.analyzeDtiAndCashflowHealth(
                    installments = core.installments,
                    obligations = core.obligations,
                    monthlyIncomeToman = core.preferences.monthlyIncomeToman,
                    todayJalali = today,
                    livingExpensePercent = core.preferences.livingExpensePercent
                )
                val savingsSummary = MonthlySavingsGoalEngine.evaluateMonthlySavingsGoal(
                    goalTitleFa = core.preferences.monthlySavingsGoalTitle,
                    targetAmountToman = core.preferences.monthlySavingsTargetToman,
                    savedAmountToman = core.preferences.monthlySavingsSavedToman,
                    monthlyIncomeToman = core.preferences.monthlyIncomeToman,
                    livingExpensePercent = core.preferences.livingExpensePercent,
                    currentMonthDebtDueToman = dtiReport.currentMonthDebtDueToman,
                    todayJalali = today
                )
                val rawSnapshot = DailyAiFinancialTipEngine.buildSnapshot(
                    obligations = core.obligations,
                    installments = core.installments,
                    counterparties = core.counterparties,
                    subRecords = core.subRecords,
                    recurringItems = repository.loadRecurringCashflowItems(),
                    dtiReport = dtiReport,
                    savingsSummary = savingsSummary,
                    preferences = core.preferences,
                    todayJalali = today
                )
                val outboundSnapshot = if (activePolicy.anonymizeAiPayloads) {
                    ConnectivityPrivacyEngine.anonymizeSnapshotForPrivacy(rawSnapshot)
                } else {
                    rawSnapshot
                }

                if (core.preferences.onlineInputs.aiProviderMode == AiProviderMode.FIREBASE_AI_BUILTIN) {
                    com.example.ai.configureAppCheck(getApplication(), null)
                }

                val generatedTip = aiFinancialTipService.generateDailyFinancialTip(
                    snapshot = outboundSnapshot,
                    currencyUnit = core.preferences.currencyUnit,
                    inputs = core.preferences.onlineInputs
                )
                repository.saveCachedDailyAiTip(generatedTip)
                repository.updatePreferences { prefs ->
                    prefs.copy(
                        connectivityPrivacy = ConnectivityPrivacyEngine.recordAiRequestUsage(
                            policy = prefs.connectivityPrivacy,
                            todayJalali = today
                        )
                    )
                }
                _dailyAiTipState.value = DailyAiTipUiState.Success(
                    tip = generatedTip,
                    isCachedFromToday = false
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(AI_TIP_TAG, "Daily AI Financial Tip generation timed out", e)
                _dailyAiTipState.value = DailyAiTipUiState.Error(
                    "زمان پاسخ‌دهی هوش مصنوعی به پایان رسید (۶۰ ثانیه). لطفاً اتصال اینترنت را بررسی و مجدداً تلاش کنید."
                )
            } catch (e: CancellationException) {
                // Always re-throw CancellationException to preserve cooperative coroutine cancellation
                throw e
            } catch (e: Exception) {
                Log.e(AI_TIP_TAG, "Firebase AI Daily Financial Tip generation failed", e)
                _dailyAiTipState.value = DailyAiTipUiState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "ارتباط با سرویس هوش مصنوعی برقرار نشد. لطفاً دوباره تلاش کنید."
                )
            }
        }
    }

    // Navigation & Hierarchical Tree Drill Controls
    fun selectTab(tab: TarazinoNavTab) {
        _activeTab.value = tab
    }

    fun openCategoryFolderInTree(category: EntityCategory?) {
        _treeDrill.value = TreeDrillState(
            selectedCategory = category,
            selectedCounterpartyId = null,
            selectedObligationId = null
        )
        _activeTab.value = TarazinoNavTab.PORTFOLIO_TREE
    }

    fun selectTreeCounterparty(counterparty: CounterpartyEntity) {
        _treeDrill.value = TreeDrillState(
            selectedCategory = counterparty.categoryEnum,
            selectedCounterpartyId = counterparty.id,
            selectedObligationId = null
        )
        _activeTab.value = TarazinoNavTab.PORTFOLIO_TREE
    }

    fun selectTreeObligation(obligation: ObligationEntity, counterpartyCategory: EntityCategory?) {
        _treeDrill.value = TreeDrillState(
            selectedCategory = counterpartyCategory ?: _treeDrill.value.selectedCategory,
            selectedCounterpartyId = obligation.counterpartyId,
            selectedObligationId = obligation.id
        )
        _activeTab.value = TarazinoNavTab.PORTFOLIO_TREE
    }

    fun stepBackInTree(): Boolean {
        val cur = _treeDrill.value
        return when {
            cur.selectedObligationId != null -> {
                _treeDrill.value = cur.copy(selectedObligationId = null)
                true
            }
            cur.selectedCounterpartyId != null -> {
                _treeDrill.value = cur.copy(selectedCounterpartyId = null)
                true
            }
            cur.selectedCategory != null -> {
                _treeDrill.value = TreeDrillState()
                true
            }
            else -> false
        }
    }

    fun resetTreeToRoot() {
        _treeDrill.value = TreeDrillState()
    }

    // 3-Step Wizard Controls
    fun openStepByStepWizard(
        preselectedCategory: EntityCategory? = null,
        preselectedCounterpartyId: Long? = null
    ) {
        _wizardPreset.value = WizardLaunchPreset(
            isOpen = true,
            preselectedCategory = preselectedCategory ?: _treeDrill.value.selectedCategory,
            preselectedCounterpartyId = preselectedCounterpartyId ?: _treeDrill.value.selectedCounterpartyId
        )
    }

    fun closeStepByStepWizard() {
        _wizardPreset.value = WizardLaunchPreset(isOpen = false)
    }

    // Camera Loan Contract & Receipt Scanner Controls
    fun openContractScanner() {
        _wizardPreset.value = WizardLaunchPreset(isOpen = false)
        _isContractScannerOpen.value = true
    }

    fun closeContractScanner() {
        _isContractScannerOpen.value = false
    }

    fun openWizardFromScannedContract(extraction: ScannedContractExtraction) {
        _isContractScannerOpen.value = false
        val matchedCp = extraction.detectedCounterpartyName?.let { detectedName ->
            uiState.value.counterparties.firstOrNull { cp ->
                cp.name.contains(detectedName, ignoreCase = true) ||
                    detectedName.contains(cp.name.substringBefore(" ("), ignoreCase = true)
            }
        }
        _wizardPreset.value = WizardLaunchPreset(
            isOpen = true,
            preselectedCategory = matchedCp?.categoryEnum ?: extraction.suggestedCategory,
            preselectedCounterpartyId = matchedCp?.id,
            scannedPrefill = extraction
        )
        showToast("اطلاعات قرارداد اسکن‌شده با موفقیت در فرم ثبت وام بارگذاری شد.")
    }

    fun applyScannedReceiptToInstallment(
        installment: InstallmentEntity,
        extraction: ScannedContractExtraction
    ) {
        _isContractScannerOpen.value = false
        viewModelScope.launch {
            val today = JalaliCalendarEngine.todayJalali()
            val paidDate = extraction.firstDueDateJalali ?: today
            val scannedAmount = extraction.installmentAmountToman
                ?.takeIf { it > 0L }
                ?: installment.effectiveTotalToman
            val effectivePaid = (installment.paidAmountToman + scannedAmount)
                .coerceAtMost(installment.effectiveTotalToman)
                .coerceAtLeast(scannedAmount.coerceAtMost(installment.effectiveTotalToman))
            val tracking = extraction.trackingCode
                ?.takeIf { it.isNotBlank() }
                ?: installment.trackingCode.ifBlank { "OCR-${System.currentTimeMillis() % 10000}" }
            val updated = InstallmentScheduleEngine.applyPaymentUpdate(
                installment = installment,
                paidAmountToman = effectivePaid,
                paidDateJalali = paidDate,
                trackingCode = tracking,
                todayJalali = today
            )
            repository.updateInstallment(updated)
            _celebrationMessage.value = "رسید اسکن‌شده برای «${installment.title}» ثبت شد (کد پیگیری: $tracking)."
        }
    }

    fun saveWizardObligationAndCustomInstallments(
        obligation: ObligationEntity,
        customInstallments: List<InstallmentEntity>,
        newCounterpartyToCreate: CounterpartyEntity? = null
    ) {
        viewModelScope.launch {
            val today = JalaliCalendarEngine.todayJalali()
            val finalCounterpartyId = if (newCounterpartyToCreate != null) {
                repository.saveCounterparty(newCounterpartyToCreate.copy(createdAtJalali = today))
            } else {
                obligation.counterpartyId
            }

            val totalFromRows = customInstallments.sumOf { it.amountToman }
            val finalPrincipal = if (totalFromRows > 0L) {
                (totalFromRows - obligation.profitOrFeeToman + obligation.downPaymentToman).coerceAtLeast(totalFromRows)
            } else {
                obligation.principalAmountToman
            }

            val newObId = repository.createObligationWithSchedule(
                obligation = obligation.copy(
                    counterpartyId = finalCounterpartyId,
                    principalAmountToman = finalPrincipal,
                    installmentCount = customInstallments.size.coerceAtLeast(1),
                    firstDueDateJalali = customInstallments.firstOrNull()?.dueDateJalali ?: obligation.firstDueDateJalali,
                    createdAtJalali = today
                ),
                installments = customInstallments
            )

            _wizardPreset.value = WizardLaunchPreset(isOpen = false)
            _activeTab.value = TarazinoNavTab.PORTFOLIO_TREE
            _treeDrill.value = TreeDrillState(
                selectedCategory = newCounterpartyToCreate?.categoryEnum ?: _treeDrill.value.selectedCategory,
                selectedCounterpartyId = finalCounterpartyId,
                selectedObligationId = newObId
            )
            showToast("«${obligation.title}» با ${PersianCurrencyEngine.toPersianDigits(customInstallments.size.toString())} قسط تفکیک‌شده ثبت شد.")
        }
    }

    // Interactive Element-by-Element Spotlight Tour Controls
    fun startGuidedTour() {
        _treeDrill.value = TreeDrillState()
        _tourStepIndex.value = 0
        _activeTab.value = guidedTourSteps[0].targetTab
        _isTourActive.value = true
    }

    fun nextTourStep() {
        val next = _tourStepIndex.value + 1
        if (next < guidedTourSteps.size) {
            _tourStepIndex.value = next
            val targetStep = guidedTourSteps[next]
            if (targetStep.targetTab == TarazinoNavTab.PORTFOLIO_TREE) {
                _treeDrill.value = TreeDrillState()
            }
            _activeTab.value = targetStep.targetTab
        } else {
            finishGuidedTour()
        }
    }

    fun previousTourStep() {
        val prev = (_tourStepIndex.value - 1).coerceAtLeast(0)
        _tourStepIndex.value = prev
        val targetStep = guidedTourSteps[prev]
        if (targetStep.targetTab == TarazinoNavTab.PORTFOLIO_TREE) {
            _treeDrill.value = TreeDrillState()
        }
        _activeTab.value = targetStep.targetTab
    }

    fun finishGuidedTour() {
        _isTourActive.value = false
        _activeTab.value = TarazinoNavTab.DASHBOARD
        repository.updatePreferences { it.copy(hasCompletedGuidedTour = true) }
    }

    // Toast & Celebration Banner
    fun showToast(msg: String) {
        _toastMessage.value = PersianCurrencyEngine.formatRtlBidiSafe(msg)
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearCelebration() {
        _celebrationMessage.value = null
    }

    // Quick Pay, Batch Pay, Partial Pay, Granular Installment Edit & Snooze
    fun quickPayInstallment(installment: InstallmentEntity, trackingCode: String = "") {
        viewModelScope.launch {
            val today = JalaliCalendarEngine.todayJalali()
            val updated = InstallmentScheduleEngine.applyPaymentUpdate(
                installment = installment,
                paidAmountToman = installment.effectiveTotalToman,
                paidDateJalali = today,
                trackingCode = trackingCode.ifBlank { installment.trackingCode.ifBlank { "PAY-${System.currentTimeMillis() % 10000}" } },
                todayJalali = today
            )
            repository.updateInstallment(updated)
            _celebrationMessage.value = "تبریک! «${installment.title}» با موفقیت تسویه شد."
        }
    }

    fun batchPayInstallments(installmentIds: Set<Long>, trackingCode: String = "") {
        if (installmentIds.isEmpty()) return
        viewModelScope.launch {
            val today = JalaliCalendarEngine.todayJalali()
            val targets = uiState.value.installments.filter { it.id in installmentIds && it.statusEnum != InstallmentStatus.PAID }
            val batchCode = trackingCode.ifBlank { "BATCH-${System.currentTimeMillis() % 10000}" }
            var totalSettledToman = 0L
            targets.forEach { inst ->
                totalSettledToman += inst.remainingToman
                val updated = InstallmentScheduleEngine.applyPaymentUpdate(
                    installment = inst,
                    paidAmountToman = inst.effectiveTotalToman,
                    paidDateJalali = today,
                    trackingCode = batchCode,
                    todayJalali = today
                )
                repository.updateInstallment(updated)
            }
            val countFa = PersianCurrencyEngine.toPersianDigits(targets.size.toString())
            val amountFa = PersianCurrencyEngine.formatAmount(totalSettledToman, uiState.value.preferences.currencyUnit)
            _celebrationMessage.value = "تسویه گروهی موفق! $countFa قسط به مجموع $amountFa یکجا تسویه شد."
        }
    }

    fun applyDetailedInstallmentPayment(
        installment: InstallmentEntity,
        customTitle: String = installment.title,
        customBaseAmountToman: Long = installment.amountToman,
        customDueDateJalali: String = installment.dueDateJalali,
        paidAmountToman: Long,
        lateFeeToman: Long,
        discountToman: Long,
        paidDateJalali: String,
        trackingCode: String,
        note: String
    ) {
        viewModelScope.launch {
            val baseAdjusted = installment.copy(
                title = customTitle.ifBlank { installment.title },
                amountToman = customBaseAmountToman.coerceAtLeast(0L),
                dueDateJalali = customDueDateJalali.ifBlank { installment.dueDateJalali }
            )
            val updated = InstallmentScheduleEngine.applyPaymentUpdate(
                installment = baseAdjusted,
                paidAmountToman = paidAmountToman,
                lateFeeToman = lateFeeToman,
                discountToman = discountToman,
                paidDateJalali = paidDateJalali,
                trackingCode = trackingCode,
                note = note
            )
            repository.updateInstallment(updated)
            if (updated.statusEnum == InstallmentStatus.PAID) {
                _celebrationMessage.value = "«${updated.title}» به طور کامل تسویه شد!"
            } else {
                showToast("جزئیات «${updated.title}» به‌روزرسانی شد.")
            }
        }
    }

    fun updateInstallmentReceiptDetails(
        installment: InstallmentEntity,
        trackingCode: String,
        receiptNote: String,
        paidDateJalali: String,
        receiptAttachmentUri: String = installment.receiptAttachmentUri,
        receiptAttachmentLabel: String = installment.receiptAttachmentLabel
    ) {
        viewModelScope.launch {
            val safePaidDate = if (paidDateJalali.isNotBlank() && JalaliCalendarEngine.isValidJalaliDate(paidDateJalali)) {
                JalaliCalendarEngine.normalizeJalaliDate(paidDateJalali)
            } else {
                installment.paidDateJalali
            }
            val cleanUri = receiptAttachmentUri.trim()
            val cleanLabel = if (cleanUri.isBlank()) "" else receiptAttachmentLabel.trim()
            val updated = installment.copy(
                trackingCode = trackingCode.trim(),
                note = receiptNote.trim(),
                paidDateJalali = safePaidDate,
                receiptAttachmentUri = cleanUri,
                receiptAttachmentLabel = cleanLabel
            )
            repository.updateInstallment(updated)
            val toastMsg = if (cleanUri.isNotBlank()) {
                "رسید پیوست‌شده و یادداشت «${updated.title}» ذخیره شد."
            } else {
                "یادداشت و کد رسید «${updated.title}» ذخیره شد."
            }
            showToast(toastMsg)
        }
    }

    fun logManualPartialPaymentForDebt(
        obligationId: Long,
        paymentAmountToman: Long,
        paymentDateJalali: String = JalaliCalendarEngine.todayJalali(),
        note: String = ""
    ) {
        if (paymentAmountToman <= 0L) return
        viewModelScope.launch {
            val obligationTitle = uiState.value.obligations
                .firstOrNull { it.id == obligationId }
                ?.title
                ?: "بدهی انتخاب‌شده"
            val plan = repository.logManualPartialPaymentForDebt(
                obligationId = obligationId,
                paymentAmountToman = paymentAmountToman,
                paymentDateJalali = paymentDateJalali,
                note = note
            )
            if (plan.appliedAmountToman <= 0L) {
                showToast("این بدهی قبلاً به طور کامل تسویه شده است.")
                return@launch
            }
            val unit = uiState.value.preferences.currencyUnit
            val amountFa = PersianCurrencyEngine.formatAmount(plan.appliedAmountToman, unit)
            val pctFa = PersianCurrencyEngine.toPersianDigits(plan.newProgressPercent.toString())
            if (plan.becomesFullyPaidOff) {
                _celebrationMessage.value =
                    "تبریک! با ثبت پرداخت $amountFa، بدهی «$obligationTitle» به طور کامل (۱۰۰٪) تسویه شد و از صف گلوله برفی خارج گردید."
            } else {
                showToast("پرداخت جزئی $amountFa برای «$obligationTitle» ثبت شد • پیشرفت جدید: $pctFa٪")
            }
        }
    }

    fun addSingleCustomInstallmentToObligation(
        obligationId: Long,
        nextNumber: Int,
        title: String,
        dueDateJalali: String,
        amountToman: Long,
        isAlreadyPaid: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            val today = JalaliCalendarEngine.todayJalali()
            val status = when {
                isAlreadyPaid -> InstallmentStatus.PAID
                JalaliCalendarEngine.diffJalaliDays(today, dueDateJalali) < 0 -> InstallmentStatus.OVERDUE
                else -> InstallmentStatus.PENDING
            }
            repository.addManualInstallment(
                InstallmentEntity(
                    obligationId = obligationId,
                    installmentNumber = nextNumber,
                    title = title,
                    dueDateJalali = dueDateJalali,
                    amountToman = amountToman,
                    paidAmountToman = if (isAlreadyPaid) amountToman else 0L,
                    status = status.name,
                    paidDateJalali = if (isAlreadyPaid) today else "",
                    note = note
                )
            )
            showToast("قسط جدید «$title» به جدول اضافه شد.")
        }
    }

    fun deleteSingleInstallment(installmentId: Long, title: String) {
        viewModelScope.launch {
            repository.deleteInstallmentById(installmentId)
            showToast("ردیف «$title» حذف شد.")
        }
    }

    fun snoozeInstallmentTomorrow(installment: InstallmentEntity) {
        viewModelScope.launch {
            val tomorrow = JalaliCalendarEngine.addJalaliDays(JalaliCalendarEngine.todayJalali(), 1)
            repository.updateInstallment(installment.copy(snoozedUntilJalali = tomorrow))
            showToast("یادآوری «${installment.title}» به فردا منتقل شد.")
        }
    }

    // Counterparty (Sub-Category Provider) & Obligation Edit Actions
    fun saveCounterparty(entity: CounterpartyEntity) {
        viewModelScope.launch {
            val createdDate = entity.createdAtJalali.ifBlank { JalaliCalendarEngine.todayJalali() }
            val savedId = repository.saveCounterparty(entity.copy(createdAtJalali = createdDate))
            _treeDrill.value = _treeDrill.value.copy(
                selectedCategory = entity.categoryEnum,
                selectedCounterpartyId = savedId
            )
            showToast("زیرمجموعه / طرف‌حساب «${entity.name}» ذخیره شد.")
        }
    }

    fun deleteCounterparty(counterpartyId: Long, name: String) {
        viewModelScope.launch {
            repository.deleteCounterpartyAndLinkedData(counterpartyId)
            if (_treeDrill.value.selectedCounterpartyId == counterpartyId) {
                _treeDrill.value = _treeDrill.value.copy(selectedCounterpartyId = null, selectedObligationId = null)
            }
            showToast("زیرمجموعه «$name» و تعهدات مرتبط حذف شد.")
        }
    }

    fun updateObligationDetails(obligation: ObligationEntity) {
        viewModelScope.launch {
            repository.updateObligation(obligation)
            showToast("مشخصات پرونده «${obligation.title}» با موفقیت ویرایش شد.")
        }
    }

    fun updateObligationColorTag(
        obligation: ObligationEntity,
        scope: com.example.data.LoanOwnershipScope,
        customLabel: String,
        colorHex: Long
    ) {
        viewModelScope.launch {
            val cleanLabel = com.example.domain.LoanColorTagEngine.sanitizeTagLabel(customLabel)
            val cleanColor = if (colorHex == 0L) 0L else com.example.domain.LoanColorTagEngine.sanitizeOpaqueColor(colorHex)
            repository.updateObligationColorTag(
                obligationId = obligation.id,
                ownershipScope = scope.name,
                customTagLabel = cleanLabel,
                customTagColorHex = cleanColor
            )
            val resolvedLabel = cleanLabel.ifBlank { scope.labelFa }
            showToast("برچسب رنگی «$resolvedLabel» روی «${obligation.title}» ثبت شد.")
        }
    }

    fun addSubRecordToObligation(obligation: ObligationEntity, subRecord: LedgerSubRecordEntity) {
        viewModelScope.launch {
            repository.addSubRecordAndSyncLedger(obligation, subRecord)
            showToast("ریزتراکنش جدید در پرونده «${obligation.title}» ثبت شد.")
        }
    }

    fun deleteObligation(obligationId: Long, title: String) {
        viewModelScope.launch {
            repository.deleteObligation(obligationId)
            if (_treeDrill.value.selectedObligationId == obligationId) {
                _treeDrill.value = _treeDrill.value.copy(selectedObligationId = null)
            }
            showToast("پرونده «$title» حذف شد.")
        }
    }

    // Intelligence Simulator, Budget Planner & Heatmap Controls
    fun updateExtraPayoffBudget(budgetToman: Long) {
        _extraPayoffBudgetToman.value = budgetToman.coerceAtLeast(0L)
    }

    fun changeHeatmapMonth(deltaMonths: Int) {
        val (y, m) = _heatmapYearMonth.value
        val cur = "%04d/%02d/01".format(java.util.Locale.US, y, m)
        val next = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.addJalaliMonths(cur, deltaMonths))
        _heatmapYearMonth.value = next.year to next.month
    }

    fun updateBudgetPlannerSettings(monthlyIncomeToman: Long, livingExpensePercent: Int, alertDays: Int) {
        repository.updatePreferences {
            it.copy(
                monthlyIncomeToman = monthlyIncomeToman.coerceAtLeast(0L),
                livingExpensePercent = livingExpensePercent.coerceIn(20, 80),
                alertAdvanceDays = alertDays.coerceIn(1, 30)
            )
        }
        com.example.notification.GoalThresholdNotificationManager.enqueueBackgroundThresholdCheck(
            getApplication()
        )
        showToast("برنامه بودجه ماهانه و سقف مجاز اقساط به‌روزرسانی شد.")
    }

    fun updateAlertAdvanceDays(alertDays: Int) {
        val safeDays = alertDays.coerceIn(1, 30)
        repository.updatePreferences {
            it.copy(alertAdvanceDays = safeDays)
        }
    }

    fun updateMonthlySavingsGoal(
        titleFa: String,
        targetAmountToman: Long,
        savedAmountToman: Long
    ) {
        val cleanTitle = titleFa.trim().ifBlank { "پس‌انداز و ذخیره طلایی ماه" }
        val safeTarget = targetAmountToman.coerceAtLeast(0L)
        val safeSaved = savedAmountToman.coerceAtLeast(0L)
        repository.updatePreferences {
            it.copy(
                monthlySavingsGoalTitle = cleanTitle,
                monthlySavingsTargetToman = safeTarget,
                monthlySavingsSavedToman = safeSaved
            )
        }
        com.example.notification.GoalThresholdNotificationManager.enqueueBackgroundThresholdCheck(
            getApplication()
        )
        com.example.notification.MonthlySavingsPaceNotificationManager.enqueueBackgroundPaceCheck(
            getApplication()
        )
        val thresholdPct = com.example.notification.GoalThresholdNotificationManager.getSavingsThresholdPercent(
            getApplication()
        )
        val actualPct = if (safeTarget > 0L) ((safeSaved * 100L) / safeTarget).toInt() else 0
        if (safeTarget > 0L && safeSaved >= safeTarget) {
            _celebrationMessage.value = "تبریک! هدف پس‌انداز ماهانه «$cleanTitle» به طور کامل محقق شد ✨"
        } else if (safeTarget > 0L && actualPct >= thresholdPct) {
            _celebrationMessage.value = "اعلان آستانه هدف: به ${PersianCurrencyEngine.toPersianDigits(actualPct.toString())}٪ از هدف پس‌انداز «$cleanTitle» رسیدید!"
        } else {
            showToast("هدف پس‌انداز ماهانه «$cleanTitle» ذخیره و به‌روزرسانی شد.")
        }
    }

    fun recordMonthlySavingsDeposit(deltaAmountToman: Long) {
        val currentPrefs = repository.preferencesState.value
        val newSaved = (currentPrefs.monthlySavingsSavedToman + deltaAmountToman).coerceAtLeast(0L)
        val target = currentPrefs.monthlySavingsTargetToman
        repository.updatePreferences {
            it.copy(monthlySavingsSavedToman = newSaved)
        }
        com.example.notification.GoalThresholdNotificationManager.enqueueBackgroundThresholdCheck(
            getApplication()
        )
        com.example.notification.MonthlySavingsPaceNotificationManager.enqueueBackgroundPaceCheck(
            getApplication()
        )
        val thresholdPct = com.example.notification.GoalThresholdNotificationManager.getSavingsThresholdPercent(
            getApplication()
        )
        val actualPct = if (target > 0L) ((newSaved * 100L) / target).toInt() else 0
        val formattedDelta = PersianCurrencyEngine.formatAmount(
            amountToman = kotlin.math.abs(deltaAmountToman),
            unit = currentPrefs.currencyUnit
        )
        if (deltaAmountToman > 0L && target > 0L && newSaved >= target && currentPrefs.monthlySavingsSavedToman < target) {
            _celebrationMessage.value = "تبریک! با افزودن $formattedDelta به هدف پس‌انداز ماهانه رسیدید ✨"
        } else if (deltaAmountToman > 0L && target > 0L && actualPct >= thresholdPct) {
            _celebrationMessage.value = "عبور از آستانه ${PersianCurrencyEngine.toPersianDigits(thresholdPct.toString())}٪ هدف پس‌انداز (${PersianCurrencyEngine.toPersianDigits(actualPct.toString())}٪ محقق شد)!"
        } else if (deltaAmountToman >= 0L) {
            showToast("مبلغ $formattedDelta به پس‌انداز ماه جاری اضافه شد.")
        } else {
            showToast("مبلغ $formattedDelta از اندوخته ماه جاری کسر شد.")
        }
    }

    // A4 Report & Excel Export Studio Controls
    fun openA4ReportPreview(
        reportTitleFa: String = "گزارش جامع وضعیت اقساط، وام‌ها و تعهدات مالی",
        subtitleFa: String = "صورتحساب رسمی ترازینو — تفکیک کامل اقساط، پرداخت‌ها و مانده تعهدات",
        filterCounterpartyId: Long? = null,
        filterObligationId: Long? = null
    ) {
        val state = uiState.value
        val payload = if (filterCounterpartyId == null && filterObligationId == null) {
            val compReport = com.example.export.ComprehensiveFinancialPdfReportEngine.buildComprehensiveSummaryReport(
                obligations = state.obligations,
                installments = state.installments,
                counterparties = state.counterparties,
                monthlyIncomeToman = state.preferences.monthlyIncomeToman,
                livingExpensePercent = state.preferences.livingExpensePercent,
                savingsGoalTitleFa = state.preferences.monthlySavingsGoalTitle,
                savingsTargetToman = state.preferences.monthlySavingsTargetToman,
                savingsSavedToman = state.preferences.monthlySavingsSavedToman,
                currencyUnit = state.preferences.currencyUnit
            )
            com.example.export.ComprehensiveFinancialPdfReportEngine.toA4PreviewPayload(compReport)
        } else {
            ReportExportEngine.buildReportPayload(
                reportTitleFa = reportTitleFa,
                subtitleFa = subtitleFa,
                obligations = state.obligations,
                installments = state.installments,
                counterparties = state.counterparties,
                currencyUnit = state.preferences.currencyUnit,
                filterCounterpartyId = filterCounterpartyId,
                filterObligationId = filterObligationId
            )
        }
        _activeA4Report.value = payload
    }

    fun openCustomA4ReportPayload(payload: A4ReportPayload) {
        _activeA4Report.value = payload
    }

    fun closeA4ReportPreview() {
        _activeA4Report.value = null
    }

    fun exportA4Pdf(context: Context, payload: A4ReportPayload) {
        viewModelScope.launch {
            val state = uiState.value
            val compReport = com.example.export.ComprehensiveFinancialPdfReportEngine.buildComprehensiveSummaryReport(
                obligations = state.obligations,
                installments = state.installments,
                counterparties = state.counterparties,
                monthlyIncomeToman = state.preferences.monthlyIncomeToman,
                livingExpensePercent = state.preferences.livingExpensePercent,
                savingsGoalTitleFa = state.preferences.monthlySavingsGoalTitle,
                savingsTargetToman = state.preferences.monthlySavingsTargetToman,
                savingsSavedToman = state.preferences.monthlySavingsSavedToman,
                currencyUnit = state.preferences.currencyUnit,
                fixedDocumentId = payload.trackingId
            )
            com.example.export.ComprehensiveFinancialPdfReportEngine.generateAndSavePrintablePdfFile(
                context = context,
                report = compReport
            )
            val file = ReportExportEngine.saveAndSharePdfFile(context, payload)
            showToast("فایل PDF استاندارد A4 (${file.name}) در بایگانی ذخیره و آماده چاپ شد.")
        }
    }

    fun exportAndShareMonthlyFinancialPdf(
        context: Context,
        payload: com.example.export.MonthlyFinancialPdfReportPayload
    ) {
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.export.MonthlyFinancialPdfReportEngine.generateAndShareMonthlyPdf(
                    context = context,
                    payload = payload
                )
            }
            showToast("گزارش PDF ماهانه ${payload.monthTitleFa} (${file.name}) آماده اشتراک‌گذاری محلی شد.")
        }
    }

    fun openMonthlyFinancialPdfLocally(
        context: Context,
        payload: com.example.export.MonthlyFinancialPdfReportPayload
    ) {
        viewModelScope.launch {
            val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.export.MonthlyFinancialPdfReportEngine.generateAndOpenMonthlyPdfLocally(
                    context = context,
                    payload = payload
                )
            }
            showToast("فایل PDF ماهانه (${file.name}) باز شد.")
        }
    }

    fun exportRtlExcel(context: Context, payload: A4ReportPayload) {
        viewModelScope.launch {
            val file = ReportExportEngine.saveAndShareRtlExcelFile(context, payload)
            showToast("فایل اکسل راست‌به‌چپ (${file.name}) تولید شد.")
        }
    }

    fun exportUtf8Csv(context: Context, payload: A4ReportPayload) {
        viewModelScope.launch {
            val file = ReportExportEngine.saveAndShareCsvFile(context, payload)
            showToast("فایل CSV مجهز به UTF-8 BOM (${file.name}) تولید شد.")
        }
    }

    // Security Vault Controls
    fun togglePrivacyMask() {
        repository.updatePreferences { it.copy(privacyMaskEnabled = !it.privacyMaskEnabled) }
    }

    private fun hasActiveAppLock(prefs: UserPreferencesState = repository.preferencesState.value): Boolean {
        return prefs.pinHash.isNotBlank() || prefs.biometricEnabled
    }

    fun lockAppImmediately() {
        if (hasActiveAppLock()) {
            _isVaultLocked.value = true
        } else {
            showToast("ابتدا از بخش تنظیمات امنیت یک رمز پین ۴ یا ۶ رقمی یا احراز هویت بیومتریک تعریف کنید.")
        }
    }

    fun onAppBackgrounded() {
        val prefs = repository.preferencesState.value
        if (!hasActiveAppLock(prefs)) return
        val now = System.currentTimeMillis()
        lastBackgroundedEpochMs = now
        if (prefs.autoLockMinutes <= 0) {
            _isVaultLocked.value = true
        }
    }

    fun onAppForegrounded() {
        val prefs = repository.preferencesState.value
        val bgAt = lastBackgroundedEpochMs
        lastBackgroundedEpochMs = null
        if (SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = hasActiveAppLock(prefs),
                backgroundedAtEpochMs = bgAt,
                resumedAtEpochMs = System.currentTimeMillis(),
                autoLockMinutes = prefs.autoLockMinutes
            )
        ) {
            _isVaultLocked.value = true
        }
    }

    fun setAutoLockMinutes(minutes: Int) {
        val sanitized = if (minutes in SecurityVaultEngine.AUTO_LOCK_TIMEOUT_PRESETS_MINUTES) {
            minutes
        } else {
            1
        }
        repository.updatePreferences { it.copy(autoLockMinutes = sanitized) }
        showToast("زمان قفل خودکار پس از خروج به «${SecurityVaultEngine.autoLockLabelFa(sanitized)}» تنظیم شد.")
    }

    fun configureSecurityPin(
        newPin: String,
        pinLength: Int,
        biometricEnabled: Boolean,
        recoveryQuestion: String,
        recoveryAnswer: String
    ) {
        val prefs = repository.preferencesState.value
        val existingHash = prefs.pinHash
        val biometricReady = com.example.core.BiometricPromptAuthenticator
            .queryHardwareStatus(getApplication())
            .isReadyToAuthenticate

        if (biometricEnabled && !biometricReady && newPin.isBlank() && existingHash.isBlank()) {
            showToast("حسگر بیومتریک در این دستگاه آماده نیست؛ لطفاً یک رمز پین ۴ یا ۶ رقمی تعریف کنید.")
            return
        }

        if (newPin.isBlank() && existingHash.isNotBlank()) {
            repository.updatePreferences {
                it.copy(
                    biometricEnabled = biometricEnabled && biometricReady,
                    recoveryQuestion = recoveryQuestion.ifBlank { it.recoveryQuestion },
                    recoveryAnswerHash = if (recoveryAnswer.isNotBlank()) {
                        SecurityVaultEngine.hashWithSalt(recoveryAnswer)
                    } else {
                        it.recoveryAnswerHash
                    }
                )
            }
            showToast(
                if (biometricEnabled && biometricReady) {
                    "احراز هویت بیومتریک (اثر انگشت / تشخیص چهره) برای خزانه مالی فعال شد."
                } else if (biometricEnabled) {
                    "حسگر بیومتریک روی دستگاه فعال نیست؛ قفل با رمز پین حفظ شد."
                } else {
                    "تنظیمات خزانه امنیتی به‌روزرسانی شد."
                }
            )
            return
        }

        if (newPin.isBlank() && existingHash.isBlank() && biometricEnabled && biometricReady) {
            val answerHash = if (recoveryAnswer.isNotBlank()) {
                SecurityVaultEngine.hashWithSalt(recoveryAnswer)
            } else {
                prefs.recoveryAnswerHash
            }
            repository.updatePreferences {
                it.copy(
                    biometricEnabled = true,
                    pinFailedAttempts = 0,
                    pinLockoutUntilEpochMs = 0L,
                    recoveryQuestion = recoveryQuestion.ifBlank { it.recoveryQuestion },
                    recoveryAnswerHash = answerHash
                )
            }
            showToast("قفل بیومتریک دستگاه فعال شد. پیشنهاد می‌شود برای اطمینان، رمز پین پشتیبان نیز تعریف کنید.")
            return
        }

        if (!SecurityVaultEngine.isValidPinFormat(newPin)) {
            showToast("رمز پین باید دقیقاً ۴ یا ۶ رقم عددی باشد.")
            return
        }
        val cleanLength = PersianCurrencyEngine.toEnglishDigits(newPin.trim()).length
        val pinHash = SecurityVaultEngine.hashWithSalt(newPin)
        val answerHash = if (recoveryAnswer.isNotBlank()) {
            SecurityVaultEngine.hashWithSalt(recoveryAnswer)
        } else {
            prefs.recoveryAnswerHash
        }
        repository.updatePreferences {
            it.copy(
                pinHash = pinHash,
                pinLength = if (cleanLength == 6) 6 else 4,
                biometricEnabled = biometricEnabled && biometricReady,
                pinFailedAttempts = 0,
                pinLockoutUntilEpochMs = 0L,
                recoveryQuestion = recoveryQuestion.ifBlank { it.recoveryQuestion },
                recoveryAnswerHash = answerHash
            )
        }
        showToast("قفل امنیتی پین با رمزنگاری استاندارد PBKDF2 فعال و ذخیره شد.")
    }

    fun setBiometricLockEnabledImmediate(enabled: Boolean) {
        val capability = com.example.core.BiometricPromptAuthenticator.queryCapabilityInfo(getApplication())
        if (enabled && !capability.status.isReadyToAuthenticate) {
            showToast(capability.status.detailDescriptionFa)
            return
        }
        repository.updatePreferences {
            it.copy(
                biometricEnabled = enabled,
                pinFailedAttempts = 0,
                pinLockoutUntilEpochMs = 0L
            )
        }
        if (!enabled && repository.preferencesState.value.pinHash.isBlank()) {
            _isVaultLocked.value = false
        }
        showToast(
            if (enabled) {
                "قفل بیومتریک (${capability.supportedModalitiesLabelFa}) برای محافظت از داده‌های مالی فعال شد."
            } else {
                "ورود بیومتریک غیرفعال شد."
            }
        )
    }

    fun verifyCurrentPinForSensitiveAction(inputPin: String): Boolean {
        val prefs = repository.preferencesState.value
        val now = System.currentTimeMillis()
        val currentLockout = com.example.core.PinLockoutState(
            failedAttempts = prefs.pinFailedAttempts,
            lockoutUntilEpochMs = prefs.pinLockoutUntilEpochMs
        )
        if (SecurityVaultEngine.isLockedOut(currentLockout, now)) {
            val secs = SecurityVaultEngine.getRemainingLockoutSeconds(currentLockout, now)
            showToast("تعداد تلاش ناموفق بیش از حد مجاز است؛ لطفاً ${PersianCurrencyEngine.toPersianDigits(secs.toString())} ثانیه صبر کنید.")
            return false
        }
        val verified = SecurityVaultEngine.verifyPin(inputPin, prefs.pinHash)
        if (verified) {
            val upgradedHash = if (SecurityVaultEngine.needsHashUpgrade(prefs.pinHash)) {
                SecurityVaultEngine.hashWithSalt(inputPin)
            } else {
                prefs.pinHash
            }
            repository.updatePreferences {
                it.copy(
                    pinHash = upgradedHash,
                    pinFailedAttempts = 0,
                    pinLockoutUntilEpochMs = 0L
                )
            }
        } else {
            val next = SecurityVaultEngine.recordFailedPinAttempt(currentLockout, now)
            repository.updatePreferences {
                it.copy(
                    pinFailedAttempts = next.failedAttempts,
                    pinLockoutUntilEpochMs = next.lockoutUntilEpochMs
                )
            }
        }
        return verified
    }

    fun removeSecurityPin() {
        repository.updatePreferences {
            it.copy(
                pinHash = "",
                biometricEnabled = false,
                pinFailedAttempts = 0,
                pinLockoutUntilEpochMs = 0L
            )
        }
        _isVaultLocked.value = false
        showToast("قفل امنیتی برنامه با موفقیت غیرفعال شد.")
    }

    fun attemptUnlockWithPin(inputPin: String): Boolean {
        val prefs = repository.preferencesState.value
        val now = System.currentTimeMillis()
        val currentLockout = com.example.core.PinLockoutState(
            failedAttempts = prefs.pinFailedAttempts,
            lockoutUntilEpochMs = prefs.pinLockoutUntilEpochMs
        )
        if (SecurityVaultEngine.isLockedOut(currentLockout, now)) {
            return false
        }
        val verified = SecurityVaultEngine.verifyPin(inputPin, prefs.pinHash)
        if (verified) {
            val upgradedHash = if (SecurityVaultEngine.needsHashUpgrade(prefs.pinHash)) {
                SecurityVaultEngine.hashWithSalt(inputPin)
            } else {
                prefs.pinHash
            }
            repository.updatePreferences {
                it.copy(
                    pinHash = upgradedHash,
                    pinFailedAttempts = 0,
                    pinLockoutUntilEpochMs = 0L
                )
            }
            _isVaultLocked.value = false
        } else {
            val nextLockout = SecurityVaultEngine.recordFailedPinAttempt(currentLockout, now)
            repository.updatePreferences {
                it.copy(
                    pinFailedAttempts = nextLockout.failedAttempts,
                    pinLockoutUntilEpochMs = nextLockout.lockoutUntilEpochMs
                )
            }
        }
        return verified
    }

    fun unlockViaBiometricSensor() {
        repository.updatePreferences {
            it.copy(pinFailedAttempts = 0, pinLockoutUntilEpochMs = 0L)
        }
        _isVaultLocked.value = false
        showToast("احراز هویت بیومتریک با موفقیت انجام شد.")
    }

    fun attemptRecoveryUnlock(answer: String): Boolean {
        val prefs = repository.preferencesState.value
        val ok = SecurityVaultEngine.verifyRecoveryAnswer(answer, prefs.recoveryAnswerHash)
        if (ok) {
            val upgradedRecoveryHash = if (SecurityVaultEngine.needsHashUpgrade(prefs.recoveryAnswerHash)) {
                SecurityVaultEngine.hashWithSalt(answer)
            } else {
                prefs.recoveryAnswerHash
            }
            repository.updatePreferences {
                it.copy(
                    recoveryAnswerHash = upgradedRecoveryHash,
                    pinFailedAttempts = 0,
                    pinLockoutUntilEpochMs = 0L
                )
            }
            _isVaultLocked.value = false
            showToast("بازیابی امنیتی تایید شد. قفل برنامه باز گردید.")
        }
        return ok
    }

    // Personalization & Settings
    fun setThemeMode(mode: TarazinoThemeMode) {
        val isDark = com.example.ui.theme.ThemeSwitcherEngine.isDarkThemeMode(mode)
        repository.updatePreferences {
            it.copy(
                themeMode = mode,
                followSystemDarkMode = false,
                preferredDarkThemeMode = if (isDark) mode else it.preferredDarkThemeMode,
                preferredLightThemeMode = if (!isDark) mode else it.preferredLightThemeMode
            )
        }
    }

    fun toggleGlobalDarkMode(isCurrentlyDark: Boolean) {
        val prefs = repository.preferencesState.value
        val nextMode = com.example.ui.theme.ThemeSwitcherEngine.toggleGlobalDarkMode(
            isCurrentlyDark = isCurrentlyDark,
            preferredDarkThemeMode = prefs.preferredDarkThemeMode,
            preferredLightThemeMode = prefs.preferredLightThemeMode
        )
        setThemeMode(nextMode)
    }

    fun setFollowSystemDarkMode(enabled: Boolean) {
        repository.updatePreferences { it.copy(followSystemDarkMode = enabled) }
        showToast(
            if (enabled) {
                "پوسته برنامه به‌صورت خودکار با حالت تاریک/روشن سیستم اندروید هماهنگ شد."
            } else {
                "انتخاب دستی حالت تاریک و روشن فعال شد."
            }
        )
    }

    fun setCurrencyUnit(unit: CurrencyUnit) {
        repository.updatePreferences { it.copy(currencyUnit = unit) }
    }

    fun setFontScale(scale: FontScalePreset) {
        repository.updatePreferences { it.copy(fontScale = scale) }
    }

    fun saveAutomatedPaymentSchedule(enabled: Boolean, primaryDay: Int, secondaryDay: Int?) {
        val safePrimary = if (enabled) primaryDay.coerceIn(1, 30) else 0
        val safeSecondary = if (enabled && secondaryDay != null && secondaryDay in 1..30) secondaryDay else 0
        repository.updatePreferences {
            it.copy(
                autoPaymentScheduleEnabled = enabled,
                preferredAutoPayDayOfMonth = safePrimary,
                preferredSecondaryPayDayOfMonth = safeSecondary
            )
        }
        if (enabled) {
            val dayFa = PersianCurrencyEngine.toPersianDigits(safePrimary.toString())
            val msg = if (safeSecondary > 0) {
                val secFa = PersianCurrencyEngine.toPersianDigits(safeSecondary.toString())
                "زمان‌بند خودکار برای روزهای $dayFa و $secFa هر ماه شمسی فعال شد."
            } else {
                "زمان‌بند خودکار پرداخت اقساط برای روز $dayFa هر ماه شمسی فعال شد."
            }
            showToast(msg)
        } else {
            showToast("زمان‌بند خودکار ماهانه پرداخت اقساط غیرفعال شد.")
        }
    }

    // Dashboard Reorderable Grid & Module Prioritization Controls
    fun moveDashboardModule(fromIndex: Int, toIndex: Int) {
        repository.updatePreferences { prefs ->
            prefs.copy(
                dashboardLayoutConfig = com.example.domain.DashboardLayoutGridEngine.moveModule(
                    config = prefs.dashboardLayoutConfig,
                    fromIndex = fromIndex,
                    toIndex = toIndex
                )
            )
        }
    }

    fun moveDashboardModuleByDelta(moduleId: com.example.domain.DashboardModuleId, delta: Int) {
        repository.updatePreferences { prefs ->
            prefs.copy(
                dashboardLayoutConfig = com.example.domain.DashboardLayoutGridEngine.moveModuleByDelta(
                    config = prefs.dashboardLayoutConfig,
                    moduleId = moduleId,
                    delta = delta
                )
            )
        }
    }

    fun pinDashboardModuleToTop(moduleId: com.example.domain.DashboardModuleId) {
        repository.updatePreferences { prefs ->
            prefs.copy(
                dashboardLayoutConfig = com.example.domain.DashboardLayoutGridEngine.pinModuleToTop(
                    config = prefs.dashboardLayoutConfig,
                    moduleId = moduleId
                )
            )
        }
        showToast("ماژول «${moduleId.shortTitleFa}» به بالاترین اولویت داشبورد منتقل شد.")
    }

    fun toggleDashboardModuleVisibility(moduleId: com.example.domain.DashboardModuleId) {
        val current = repository.preferencesState.value.dashboardLayoutConfig
        val updated = com.example.domain.DashboardLayoutGridEngine.toggleModuleVisibility(current, moduleId)
        if (updated == current) {
            showToast("حداقل یک ماژول باید در داشبورد فعال باقی بماند.")
            return
        }
        repository.updatePreferences { it.copy(dashboardLayoutConfig = updated) }
    }

    fun applyDashboardFocusPreset(preset: com.example.domain.DashboardFocusPreset) {
        repository.updatePreferences { prefs ->
            prefs.copy(
                dashboardLayoutConfig = com.example.domain.DashboardLayoutGridEngine.applyFocusPreset(
                    preset = preset,
                    preserveHidden = prefs.dashboardLayoutConfig.hiddenModules
                )
            )
        }
        showToast("چیدمان داشبورد به حالت «${preset.labelFa}» تغییر کرد.")
    }

    fun resetDashboardLayoutToDefault() {
        repository.updatePreferences { prefs ->
            prefs.copy(
                dashboardLayoutConfig = com.example.domain.DashboardLayoutGridEngine.defaultConfig()
            )
        }
        showToast("چیدمان داشبورد به ترتیب استاندارد ترازینو بازنشانی شد.")
    }

    // Data Reset & JSON Backup (debug-only sample reload)
    fun clearAllDataToZero() {
        viewModelScope.launch {
            repository.clearAllDataToZero()
            _treeDrill.value = TreeDrillState()
            showToast("تمامی داده‌های ثبت‌شده پاکسازی شد. اکنون می‌توانید از صفر شروع کنید.")
        }
    }

    fun restoreDemoSeedData() {
        if (!TarazinoDatabase.shouldSeedSampleData()) return
        viewModelScope.launch {
            if (repository.reloadDemoSeedData()) {
                _treeDrill.value = TreeDrillState()
                showToast("داده‌های نمونه ساختار درختی (اسنپ‌پی، دیجی‌پی، بانک مهر و...) بازگردانی شد.")
            }
        }
    }

    fun exportFullBackupJson(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportFullBackupJson()
            onResult(json)
            showToast("پشتیبان کامل JSON آماده کپی و ذخیره‌سازی شد.")
        }
    }

    fun importFullBackupJson(jsonStr: String) {
        viewModelScope.launch {
            val ok = repository.importFullBackupJson(jsonStr)
            if (ok) {
                showToast("فایل پشتیبان JSON با موفقیت بازیابی شد!")
            } else {
                showToast("خطا در ساختار فایل JSON واردشده.")
            }
        }
    }

    // =========================================================================
    // ENCRYPTED LOCAL FOLDER BACKUP & RESTORE (AES-256-GCM + SAF / PRIVATE VAULT)
    // =========================================================================

    private val _localEncryptedBackupUiState = MutableStateFlow(
        com.example.core.LocalEncryptedBackupUiState(
            selectedFolderTreeUri = repository.getSavedLocalBackupFolderTreeUri(),
            selectedFolderDisplayName = repository.getSavedLocalBackupFolderDisplayName(),
            isUsingCustomFolder = repository.getSavedLocalBackupFolderTreeUri() != null,
            lastBackupJalali = repository.getLastEncryptedBackupJalali(),
            lastBackupFileName = repository.getLastEncryptedBackupFileName()
        )
    )
    val localEncryptedBackupUiState: StateFlow<com.example.core.LocalEncryptedBackupUiState> =
        _localEncryptedBackupUiState.asStateFlow()

    fun refreshLocalEncryptedBackups() {
        viewModelScope.launch {
            val treeUri = repository.getSavedLocalBackupFolderTreeUri()
            val folderName = repository.getSavedLocalBackupFolderDisplayName()
            val files = repository.listLocalEncryptedBackups()
            _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                selectedFolderTreeUri = treeUri,
                selectedFolderDisplayName = folderName,
                isUsingCustomFolder = treeUri != null,
                savedBackupFiles = files,
                lastBackupJalali = repository.getLastEncryptedBackupJalali(),
                lastBackupFileName = repository.getLastEncryptedBackupFileName()
            )
        }
    }

    fun selectLocalBackupFolderTreeUri(treeUriString: String?, customDisplayName: String? = null) {
        viewModelScope.launch {
            repository.saveLocalBackupFolderTreeUri(treeUriString, customDisplayName)
            val files = repository.listLocalEncryptedBackups()
            val resolvedName = repository.getSavedLocalBackupFolderDisplayName()
            _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                selectedFolderTreeUri = repository.getSavedLocalBackupFolderTreeUri(),
                selectedFolderDisplayName = resolvedName,
                isUsingCustomFolder = repository.getSavedLocalBackupFolderTreeUri() != null,
                savedBackupFiles = files,
                lastSuccessMessageFa = "پوشه محلی پشتیبان‌گیری تنظیم شد: $resolvedName",
                lastErrorMessageFa = null
            )
            showToast("پوشه ذخیره پشتیبان رمزنگاری‌شده بروزرسانی شد.")
        }
    }

    fun exportEncryptedBackupToLocalFolder(passphrase: String) {
        viewModelScope.launch {
            _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                isBusy = true,
                busyActionLabelFa = "در حال رمزنگاری AES-256 و ذخیره در پوشه محلی...",
                lastErrorMessageFa = null,
                lastSuccessMessageFa = null
            )
            try {
                val (entry, counts) = repository.exportEncryptedBackupToLocalFolder(passphrase)
                val files = repository.listLocalEncryptedBackups()
                val totalFa = PersianCurrencyEngine.toPersianDigits(counts.totalRecords.toString())
                val successMsg = "فایل رمزنگاری‌شده «${entry.fileName}» با $totalFa رکورد از تمام ۸ جدول پایگاه داده ذخیره شد."
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    savedBackupFiles = files,
                    lastBackupJalali = repository.getLastEncryptedBackupJalali(),
                    lastBackupFileName = entry.fileName,
                    lastCounts = counts,
                    lastSuccessMessageFa = successMsg,
                    lastErrorMessageFa = null
                )
                showToast("پشتیبان رمزنگاری‌شده با موفقیت در پوشه محلی ذخیره شد.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: com.example.core.EncryptedBackupException) {
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastErrorMessageFa = e.messageFa,
                    lastSuccessMessageFa = null
                )
                showToast(e.messageFa)
            } catch (e: Exception) {
                Log.e("TarazinoViewModel", "Encrypted local backup export failed", e)
                val msg = "خطا در ذخیره فایل پشتیبان رمزنگاری‌شده در پوشه محلی."
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastErrorMessageFa = msg,
                    lastSuccessMessageFa = null
                )
                showToast(msg)
            }
        }
    }

    fun importEncryptedBackupFromLocalEntry(
        entry: com.example.core.LocalBackupFileEntry,
        passphrase: String
    ) {
        viewModelScope.launch {
            _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                isBusy = true,
                busyActionLabelFa = "در حال رمزگشایی و بازیابی اتمی پایگاه داده...",
                lastErrorMessageFa = null,
                lastSuccessMessageFa = null
            )
            try {
                val counts = repository.importEncryptedBackupFromLocalEntry(entry, passphrase)
                _treeDrill.value = TreeDrillState()
                val totalFa = PersianCurrencyEngine.toPersianDigits(counts.totalRecords.toString())
                val successMsg = "بازیابی کامل از «${entry.fileName}» انجام شد ($totalFa رکورد در ۸ جدول پایگاه داده)."
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastCounts = counts,
                    lastSuccessMessageFa = successMsg,
                    lastErrorMessageFa = null
                )
                showToast("پایگاه داده آفلاین با موفقیت از فایل رمزنگاری‌شده بازیابی شد.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: com.example.core.EncryptedBackupException) {
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastErrorMessageFa = e.messageFa,
                    lastSuccessMessageFa = null
                )
                showToast(e.messageFa)
            } catch (e: Exception) {
                Log.e("TarazinoViewModel", "Encrypted local backup import failed", e)
                val msg = "خطا در رمزگشایی یا بازیابی فایل پشتیبان."
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastErrorMessageFa = msg,
                    lastSuccessMessageFa = null
                )
                showToast(msg)
            }
        }
    }

    fun importEncryptedBackupFromDocumentUri(
        documentUriString: String,
        displayName: String,
        passphrase: String
    ) {
        viewModelScope.launch {
            _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                isBusy = true,
                busyActionLabelFa = "در حال بررسی اصالت و بازیابی فایل انتخاب‌شده...",
                lastErrorMessageFa = null,
                lastSuccessMessageFa = null
            )
            try {
                val counts = repository.importEncryptedBackupFromDocumentUri(documentUriString, passphrase)
                _treeDrill.value = TreeDrillState()
                val totalFa = PersianCurrencyEngine.toPersianDigits(counts.totalRecords.toString())
                val successMsg = "فایل «$displayName» با موفقیت رمزگشایی و بازیابی شد ($totalFa رکورد)."
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastCounts = counts,
                    lastSuccessMessageFa = successMsg,
                    lastErrorMessageFa = null
                )
                showToast("پایگاه داده با موفقیت از فایل انتخاب‌شده بازیابی شد.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: com.example.core.EncryptedBackupException) {
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastErrorMessageFa = e.messageFa,
                    lastSuccessMessageFa = null
                )
                showToast(e.messageFa)
            } catch (e: Exception) {
                Log.e("TarazinoViewModel", "Encrypted document URI import failed", e)
                val msg = "خطا در خواندن یا رمزگشایی فایل انتخاب‌شده."
                _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                    isBusy = false,
                    busyActionLabelFa = "",
                    lastErrorMessageFa = msg,
                    lastSuccessMessageFa = null
                )
                showToast(msg)
            }
        }
    }

    fun deleteLocalEncryptedBackup(entry: com.example.core.LocalBackupFileEntry) {
        viewModelScope.launch {
            val deleted = repository.deleteLocalEncryptedBackup(entry)
            val files = repository.listLocalEncryptedBackups()
            _localEncryptedBackupUiState.value = _localEncryptedBackupUiState.value.copy(
                savedBackupFiles = files,
                lastSuccessMessageFa = if (deleted) "فایل پشتیبان «${entry.fileName}» حذف شد." else null,
                lastErrorMessageFa = if (!deleted) "حذف فایل پشتیبان ناموفق بود." else null
            )
        }
    }

    // Centralized Connectivity & Privacy Settings Controls
    fun openConnectivityPrivacyScreen() {
        _isConnectivityPrivacyOpen.value = true
    }

    fun closeConnectivityPrivacyScreen() {
        _isConnectivityPrivacyOpen.value = false
    }

    fun openLoanCalculatorScreen() {
        _isLoanCalculatorOpen.value = true
    }

    fun closeLoanCalculatorScreen() {
        _isLoanCalculatorOpen.value = false
    }

    private val _isInflationCalculatorOpen = MutableStateFlow(false)
    val isInflationCalculatorOpen: StateFlow<Boolean> = _isInflationCalculatorOpen.asStateFlow()

    fun openInflationCalculatorScreen() {
        _isInflationCalculatorOpen.value = true
    }

    fun closeInflationCalculatorScreen() {
        _isInflationCalculatorOpen.value = false
    }

    fun openBudgetTrackerScreen() {
        _isBudgetTrackerOpen.value = true
    }

    fun closeBudgetTrackerScreen() {
        _isBudgetTrackerOpen.value = false
    }

    fun openDebtStrategyCalculatorScreen() {
        _isDebtStrategyCalculatorOpen.value = true
    }

    fun closeDebtStrategyCalculatorScreen() {
        _isDebtStrategyCalculatorOpen.value = false
    }

    fun openCurrencyConverterScreen() {
        _isCurrencyConverterOpen.value = true
    }

    fun closeCurrencyConverterScreen() {
        _isCurrencyConverterOpen.value = false
    }

    fun openDebtPriorityConfigScreen() {
        _isDebtPriorityConfigOpen.value = true
    }

    fun closeDebtPriorityConfigScreen() {
        _isDebtPriorityConfigOpen.value = false
    }

    fun saveDebtPriorityConfig(config: com.example.domain.DebtPriorityConfig) {
        repository.saveDebtPriorityConfig(config)
        _isDebtPriorityConfigOpen.value = false
        val badge = com.example.domain.DebtPriorityRulesEngine.activeRuleSummaryBadgeFa(config)
        _celebrationMessage.value = "قوانین اولویت‌بندی خودکار گلوله برفی ذخیره و اعمال شد: $badge"
    }

    fun resetDebtPriorityConfig() {
        repository.resetDebtPriorityConfig()
        showToast("قوانین اولویت‌بندی بدهی‌ها به حالت پیش‌فرض (کوچک‌ترین مانده) بازگردانده شد.")
    }

    fun openTransactionTagsScreen() {
        _isTransactionTagsScreenOpen.value = true
    }

    fun closeTransactionTagsScreen() {
        _isTransactionTagsScreenOpen.value = false
    }

    fun createCustomTransactionTag(name: String, colorHex: Long): com.example.domain.TransactionLabelTag? {
        val created = repository.createCustomTransactionTag(name, colorHex)
        if (created != null) {
            showToast("برچسب سفارشی «${created.nameFa}» ساخته شد.")
        }
        return created
    }

    fun deleteCustomTransactionTag(tagId: String) {
        repository.deleteCustomTransactionTag(tagId)
        showToast("برچسب سفارشی حذف شد.")
    }

    fun toggleTransactionTag(transactionKey: String, tagId: String) {
        repository.toggleTransactionTag(transactionKey, tagId)
    }

    fun setTransactionTags(transactionKey: String, tagIds: List<String>) {
        repository.setTransactionTags(transactionKey, tagIds)
        val countFa = PersianCurrencyEngine.toPersianDigits(tagIds.size.toString())
        showToast(
            if (tagIds.isEmpty()) "برچسب‌های تراکنش پاک شد."
            else "$countFa برچسب برای تراکنش ذخیره شد."
        )
    }

    fun updateManualExchangeRate(currency: com.example.domain.ForeignDebtCurrency, rateToman: Long) {
        repository.updateManualExchangeRate(currency, rateToman)
    }

    fun resetManualExchangeRate(currency: com.example.domain.ForeignDebtCurrency) {
        repository.resetManualExchangeRate(currency)
        showToast("نرخ دستی ${currency.shortLabelFa} به نرخ پایه بازگردانده شد.")
    }

    fun recordForeignCurrencyTransaction(
        title: String,
        currency: com.example.domain.ForeignDebtCurrency,
        foreignAmount: Double,
        manualRateToman: Long,
        kind: com.example.domain.ForeignTransactionKind,
        budgetCategoryIconKey: BudgetCategoryIconKey = BudgetCategoryIconKey.OTHER,
        dateJalali: String = JalaliCalendarEngine.todayJalali(),
        note: String = ""
    ) {
        if (foreignAmount <= 0.0 || manualRateToman <= 0L) return
        viewModelScope.launch {
            val saved = repository.recordForeignCurrencyTransaction(
                title = title,
                currency = currency,
                foreignAmount = foreignAmount,
                manualRateToman = manualRateToman,
                kind = kind,
                budgetCategoryIconKey = budgetCategoryIconKey,
                dateJalali = dateJalali,
                note = note
            )
            if (saved != null) {
                if (saved.kind == com.example.domain.ForeignTransactionKind.EXPENSE) {
                    evaluateAndTriggerBudgetMilestoneAlerts(saved.dateJalali.take(7))
                }
                val unit = uiState.value.preferences.currencyUnit
                val foreignFa = com.example.domain.OfflineCurrencyDebtConverterEngine.formatForeignAmount(
                    saved.foreignAmount,
                    saved.currency
                )
                val localFa = PersianCurrencyEngine.formatAmount(saved.convertedAmountToman, unit)
                _celebrationMessage.value =
                    "تراکنش «${saved.titleFa}» ($foreignFa) با تبدیل خودکار به $localFa ثبت شد!"
            }
        }
    }

    fun deleteRecordedForeignTransaction(recordId: Long) {
        viewModelScope.launch {
            repository.deleteRecordedForeignTransaction(recordId)
            showToast("تراکنش ارزی حذف شد.")
        }
    }

    private suspend fun evaluateAndTriggerBudgetMilestoneAlerts(yearMonthJalali: String? = null) {
        val appCtx = getApplication<Application>()
        val prevNotifiedPct = if (!yearMonthJalali.isNullOrBlank()) {
            com.example.notification.MonthlyBudgetSpendingAlertNotificationManager
                .getLastNotifiedTierPercentForMonth(appCtx, yearMonthJalali)
        } else {
            0
        }
        val eval = com.example.notification.MonthlyBudgetSpendingAlertNotificationManager
            .evaluateAndNotifyOnBudgetChange(
                context = appCtx,
                targetYearMonthJalali = yearMonthJalali,
                forceNotify = false
            )
        val currTierPct = eval.highestReachedTier.thresholdPercent
        if (eval.shouldNotify && currTierPct > prevNotifiedPct) {
            showToast("${eval.notificationTitleFa} — ${eval.notificationShortTextFa}")
        }
    }

    fun saveBudgetCategory(
        id: Long,
        name: String,
        iconKey: BudgetCategoryIconKey,
        yearMonthJalali: String,
        monthlyLimitToman: Long,
        actualSpentToman: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveBudgetCategory(
                BudgetCategoryEntity(
                    id = id,
                    name = name.trim(),
                    iconKey = iconKey.name,
                    colorHex = iconKey.colorHex,
                    yearMonthJalali = yearMonthJalali,
                    monthlyLimitToman = monthlyLimitToman,
                    actualSpentToman = actualSpentToman,
                    notes = notes.trim(),
                    createdAtJalali = JalaliCalendarEngine.todayJalali()
                )
            )
            showToast(if (id == 0L) "دسته بودجه «$name» با موفقیت افزوده شد." else "تغییرات دسته بودجه «$name» ذخیره شد.")
            evaluateAndTriggerBudgetMilestoneAlerts(yearMonthJalali)
        }
    }

    fun addBudgetCategorySpending(categoryId: Long, deltaToman: Long) {
        if (deltaToman <= 0L) return
        viewModelScope.launch {
            repository.addBudgetCategorySpending(categoryId, deltaToman)
            showToast("هزینه جدید با موفقیت در بودجه ماهانه ثبت شد.")
            evaluateAndTriggerBudgetMilestoneAlerts()
        }
    }

    fun setBudgetCategorySpent(categoryId: Long, newSpentToman: Long) {
        viewModelScope.launch {
            repository.setBudgetCategorySpent(categoryId, newSpentToman.coerceAtLeast(0L))
            showToast("مبلغ هزینه‌شده به‌روزرسانی شد.")
            evaluateAndTriggerBudgetMilestoneAlerts()
        }
    }

    fun deleteBudgetCategory(categoryId: Long) {
        viewModelScope.launch {
            repository.deleteBudgetCategoryById(categoryId)
            showToast("دسته بودجه حذف شد.")
            evaluateAndTriggerBudgetMilestoneAlerts()
        }
    }

    fun createStarterBudgetCategoriesForMonth(yearMonthJalali: String) {
        viewModelScope.launch {
            val templates = com.example.domain.MonthlyBudgetTrackerEngine.buildStarterTemplatesForMonth(
                yearMonthJalali = yearMonthJalali
            )
            repository.insertBudgetCategoriesBatch(templates)
            showToast("دسته‌های پیشنهادی بودجه ماهانه ایجاد شدند.")
            evaluateAndTriggerBudgetMilestoneAlerts(yearMonthJalali)
        }
    }

    fun applyZeroBasedBudgetPlan(plan: com.example.domain.ZeroBasedBudgetPlan) {
        viewModelScope.launch {
            if (plan.monthlyIncomeToman <= 0L) {
                showToast("ابتدا مبلغ درآمد ماهانه را برای اعمال بودجه صفرمبنا وارد کنید.")
                return@launch
            }
            repository.updatePreferences {
                it.copy(
                    monthlyIncomeToman = plan.monthlyIncomeToman.coerceAtLeast(0L),
                    livingExpensePercent = plan.needsBucket.targetPercent.coerceIn(10, 85)
                )
            }
            _extraPayoffBudgetToman.value = plan.extraDebtPayoffSurplusToman.coerceAtLeast(0L)

            val existingCategories = repository.budgetCategoriesFlow.first()
            val today = JalaliCalendarEngine.todayJalali()
            val entities = com.example.domain.ZeroBasedBudgetingEngine.buildRoomBudgetCategoryEntities(
                plan = plan,
                existingMonthCategories = existingCategories,
                todayJalali = today
            )
            entities.forEach { entity ->
                repository.saveBudgetCategory(entity)
            }
            evaluateAndTriggerBudgetMilestoneAlerts(plan.yearMonthJalali)
            showToast("بودجه صفرمبنا برای ${plan.monthLabelFa} با موفقیت اعمال شد.")
        }
    }

    private val voiceExpenseAiService by lazy {
        com.example.ai.FirebaseAiVoiceExpenseService()
    }

    private val _voiceExpenseUiState = MutableStateFlow<com.example.domain.VoiceExpenseUiState>(
        com.example.domain.VoiceExpenseUiState.Idle
    )
    val voiceExpenseUiState: StateFlow<com.example.domain.VoiceExpenseUiState> =
        _voiceExpenseUiState.asStateFlow()

    fun resetVoiceExpenseUiState() {
        _voiceExpenseUiState.value = com.example.domain.VoiceExpenseUiState.Idle
    }

    fun parseAndSaveVoiceExpense(
        transcript: String,
        yearMonthJalali: String,
        onSaved: (com.example.domain.VoiceExpenseAutoSavedRecord) -> Unit = {},
        onInvalidAmount: (com.example.domain.ParsedVoiceExpenseResult) -> Unit = {}
    ) {
        val cleanTranscript = transcript.trim()
        if (cleanTranscript.isEmpty()) {
            val msg = "لطفاً جمله هزینه را بیان یا وارد کنید (مثلاً: ۵۰۰ هزار تومان خوراک)."
            _voiceExpenseUiState.value = com.example.domain.VoiceExpenseUiState.Error(msg, "")
            showToast(msg)
            return
        }
        viewModelScope.launch {
            _voiceExpenseUiState.value = com.example.domain.VoiceExpenseUiState.Parsing(cleanTranscript)
            try {
                val targetMonth = yearMonthJalali.ifBlank {
                    val today = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
                    JalaliCalendarEngine.formatMonthPrefix(today.year, today.month)
                }
                val existingMonthCategoryNames = uiState.value.budgetCategories
                    .filter { it.yearMonthJalali == targetMonth }
                    .map { "${it.iconKeyEnum.name}:${it.name}" }

                val parsed = voiceExpenseAiService.parseSpokenExpenseWithContext(
                    transcript = cleanTranscript,
                    existingCategoryNamesFa = existingMonthCategoryNames,
                    inputs = repository.preferencesState.value.onlineInputs
                )

                if (!parsed.isValidAmount || parsed.amountToman <= 0L) {
                    val invalidMsg = "مبلغ معتبری در گفتار تشخیص داده نشد؛ لطفاً مبلغ و دسته را واضح بیان کنید (مثلاً: ۵۰۰ هزار تومان خوراک یا Spent 500k on food)."
                    _voiceExpenseUiState.value = com.example.domain.VoiceExpenseUiState.Error(
                        messageFa = invalidMsg,
                        lastTranscript = cleanTranscript
                    )
                    onInvalidAmount(parsed)
                    showToast(invalidMsg)
                    return@launch
                }

                val record = repository.recordVoiceParsedExpenseToDatabase(
                    parsed = parsed,
                    yearMonthJalali = targetMonth
                )
                _voiceExpenseUiState.value = com.example.domain.VoiceExpenseUiState.Saved(record)
                onSaved(record)

                val formattedAmount = PersianCurrencyEngine.formatAmount(
                    amountToman = parsed.amountToman,
                    unit = repository.preferencesState.value.currencyUnit
                )
                val actionVerb = if (record.wasNewCategoryCreated) "ایجاد و ثبت شد" else "به بودجه اضافه شد"
                showToast("هزینه صوتی $formattedAmount در دسته «${record.updatedCategory.name}» $actionVerb.")
                evaluateAndTriggerBudgetMilestoneAlerts(targetMonth)
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                android.util.Log.e("TarazinoViewModel", "Voice expense AI parsing timed out", e)
                val timeoutMsg = "زمان پاسخ‌گویی هوش مصنوعی به پایان رسید. اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
                _voiceExpenseUiState.value = com.example.domain.VoiceExpenseUiState.Error(
                    messageFa = timeoutMsg,
                    lastTranscript = cleanTranscript
                )
                showToast(timeoutMsg)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("TarazinoViewModel", "Voice expense AI parsing failed", e)
                val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "خطا در تحلیل گفتار با هوش مصنوعی Gemini. لطفاً اتصال شبکه را بررسی کرده و دوباره تلاش کنید."
                _voiceExpenseUiState.value = com.example.domain.VoiceExpenseUiState.Error(
                    messageFa = errMsg,
                    lastTranscript = cleanTranscript
                )
                showToast(errMsg)
            }
        }
    }

    // Custom Savings Goals CRUD
    fun saveSavingsGoal(
        id: Long,
        title: String,
        category: SavingsGoalCategory,
        targetAmountToman: Long,
        savedAmountToman: Long,
        monthlyContributionTargetToman: Long,
        linkedBudgetCategoryId: Long?,
        notes: String,
        targetDateJalali: String = ""
    ) {
        viewModelScope.launch {
            val today = JalaliCalendarEngine.todayJalali()
            val resolvedTargetDate = if (targetDateJalali.isNotBlank() &&
                JalaliCalendarEngine.isValidJalaliDate(targetDateJalali)
            ) {
                JalaliCalendarEngine.normalizeJalaliDate(targetDateJalali)
            } else {
                JalaliCalendarEngine.addJalaliMonths(today, 6)
            }
            repository.saveSavingsGoal(
                SavingsGoalEntity(
                    id = id,
                    title = title.trim(),
                    category = category.name,
                    colorHex = category.colorHex,
                    targetAmountToman = targetAmountToman,
                    savedAmountToman = savedAmountToman,
                    monthlyContributionTargetToman = monthlyContributionTargetToman,
                    targetDateJalali = resolvedTargetDate,
                    linkedBudgetCategoryId = linkedBudgetCategoryId,
                    notes = notes.trim(),
                    createdAtJalali = today
                )
            )
            showToast(if (id == 0L) "هدف پس‌انداز «$title» ثبت شد." else "تغییرات هدف پس‌انداز «$title» ذخیره شد.")
            com.example.notification.MonthlySavingsPaceNotificationManager.enqueueBackgroundPaceCheck(
                getApplication()
            )
        }
    }

    fun addContributionToSavingsGoal(goalId: Long, deltaToman: Long) {
        if (deltaToman <= 0L) return
        viewModelScope.launch {
            repository.addContributionToSavingsGoal(goalId, deltaToman)
            com.example.notification.MonthlySavingsPaceNotificationManager.recordCustomGoalMonthlyDeposit(
                context = getApplication(),
                goalId = goalId,
                deltaToman = deltaToman
            )
            com.example.notification.MonthlySavingsPaceNotificationManager.enqueueBackgroundPaceCheck(
                getApplication()
            )
            showToast("واریز جدید به هدف پس‌انداز با موفقیت ثبت شد.")
        }
    }

    fun setSavingsGoalSavedAmount(goalId: Long, newSavedToman: Long) {
        viewModelScope.launch {
            repository.setSavingsGoalSavedAmount(goalId, newSavedToman.coerceAtLeast(0L))
            showToast("موجودی هدف پس‌انداز به‌روزرسانی شد.")
        }
    }

    fun upsertDebtPayoffGoal(
        obligationId: Long,
        targetPayoffDateJalali: String,
        monthlyCommitmentToman: Long = 0L,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.upsertDebtPayoffGoal(
                obligationId = obligationId,
                targetPayoffDateJalali = targetPayoffDateJalali,
                monthlyCommitmentToman = monthlyCommitmentToman,
                note = note
            )
            val dateFa = JalaliCalendarEngine.formatJalaliShortText(targetPayoffDateJalali)
            showToast("هدف تسویه بدهی برای تاریخ $dateFa با موفقیت ثبت شد.")
        }
    }

    fun deleteDebtPayoffGoal(obligationId: Long) {
        viewModelScope.launch {
            repository.deleteDebtPayoffGoalByObligationId(obligationId)
            showToast("هدف زمان‌بندی تسویه از این بدهی حذف شد.")
        }
    }

    fun upsertNetWorthSnapshot(
        yearMonthJalali: String,
        cashAndBankToman: Long,
        investmentsAndGoldToman: Long,
        propertyAndOtherAssetsToman: Long,
        extraLiabilitiesToman: Long = 0L,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.upsertNetWorthSnapshot(
                yearMonthJalali = yearMonthJalali,
                cashAndBankToman = cashAndBankToman,
                investmentsAndGoldToman = investmentsAndGoldToman,
                propertyAndOtherAssetsToman = propertyAndOtherAssetsToman,
                extraLiabilitiesToman = extraLiabilitiesToman,
                note = note
            )
            val parsed = JalaliCalendarEngine.parseJalali("${yearMonthJalali.trim().take(7)}/01")
            val monthLabel = JalaliCalendarEngine.formatJalaliMonthYear(parsed.year, parsed.month)
            showToast("تراز دارایی و بدهی $monthLabel در پایگاه داده Room ذخیره شد.")
        }
    }

    fun saveLoanCategory(
        draftId: Long = 0L,
        name: String,
        colorHex: Long,
        iconKey: com.example.data.LoanCategoryIconKey,
        baseObligationCategory: com.example.data.ObligationCategory = com.example.data.ObligationCategory.INSTALLMENT_LOAN,
        onSaved: ((com.example.data.LoanCategoryEntity) -> Unit)? = null
    ) {
        viewModelScope.launch {
            when (
                val result = repository.saveLoanCategory(
                    draftId = draftId,
                    name = name,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    baseObligationCategory = baseObligationCategory
                )
            ) {
                is com.example.domain.LoanCategoryValidationResult.Invalid -> {
                    showToast(result.reasonFa)
                }
                is com.example.domain.LoanCategoryValidationResult.Valid -> {
                    val verb = if (draftId == 0L) "ساخته شد" else "به‌روزرسانی شد"
                    showToast("دسته‌بندی «${result.sanitized.name}» با برچسب رنگی ذخیره و $verb.")
                    onSaved?.invoke(result.sanitized)
                }
            }
        }
    }

    fun deleteOrResetLoanCategory(categoryId: Long, categoryName: String) {
        viewModelScope.launch {
            repository.deleteOrResetLoanCategory(categoryId)
            val msg = if (categoryId > 0L) {
                "دسته‌بندی سفارشی «$categoryName» حذف شد."
            } else {
                "رنگ و نام پیش‌فرض «$categoryName» بازیابی شد."
            }
            showToast(msg)
        }
    }

    fun assignLoanCategoryToObligation(
        obligationId: Long,
        categoryId: Long?,
        categoryName: String? = null
    ) {
        viewModelScope.launch {
            repository.assignLoanCategoryToObligation(obligationId, categoryId)
            val label = categoryName?.takeIf { it.isNotBlank() } ?: "پیش‌فرض خودکار"
            showToast("برچسب رنگی پرونده به «$label» تغییر یافت.")
        }
    }

    fun deleteSavingsGoal(goalId: Long) {
        viewModelScope.launch {
            repository.deleteSavingsGoalById(goalId)
            showToast("هدف پس‌انداز حذف شد.")
        }
    }

    // Recurring Monthly Bills CRUD (Rent, Subscriptions, Fixed Utilities)
    fun saveRecurringBill(
        id: Long,
        title: String,
        category: RecurringBillCategory,
        amountToman: Long,
        billingCycle: RecurringBillingCycle,
        dueDayOfMonth: Int,
        isActive: Boolean,
        autoDeductFromBudget: Boolean,
        isPaidThisMonth: Boolean,
        yearMonthJalali: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveRecurringBill(
                RecurringBillEntity(
                    id = id,
                    title = title.trim(),
                    category = category.name,
                    amountToman = amountToman.coerceAtLeast(1L),
                    billingCycle = billingCycle.name,
                    dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
                    isActive = isActive,
                    autoDeductFromBudget = autoDeductFromBudget,
                    lastPaidYearMonthJalali = if (isPaidThisMonth) yearMonthJalali else "",
                    notes = notes.trim(),
                    createdAtJalali = JalaliCalendarEngine.todayJalali()
                )
            )
            showToast(
                if (id == 0L) {
                    "قبض/اشتراک «$title» ثبت شد و به طور خودکار از بودجه ماهانه کسر گردید."
                } else {
                    "تغییرات قبض/اشتراک «$title» ذخیره شد."
                }
            )
            com.example.notification.RecurringPatternAutomationManager.enqueueImmediateDatabasePatternScan(
                getApplication()
            )
        }
    }

    fun acceptRecurringPatternSuggestion(
        suggestion: com.example.domain.RecurringTransactionPatternSuggestion,
        yearMonthJalali: String = ""
    ) {
        viewModelScope.launch {
            val draft = suggestion.toDraftRecurringBillEntity(yearMonthJalali)
            repository.saveRecurringBill(draft)
            val annualFmt = PersianCurrencyEngine.formatAmount(
                amountToman = suggestion.annualProjectionImpactToman,
                unit = repository.preferencesState.value.currencyUnit
            )
            showToast(
                "«${suggestion.suggestedTitleFa}» به قبوض دوره‌ای اضافه شد (اثر پیش‌بینی ۱۲ ماهه: $annualFmt)."
            )
            com.example.notification.RecurringPatternAutomationManager.enqueueImmediateDatabasePatternScan(
                getApplication()
            )
        }
    }

    fun acceptAllRecurringPatternSuggestions(yearMonthJalali: String = "") {
        val currentSuggestions = uiState.value.recurringPatternReport.suggestions
        if (currentSuggestions.isEmpty()) return
        viewModelScope.launch {
            currentSuggestions.forEach { suggestion ->
                repository.saveRecurringBill(suggestion.toDraftRecurringBillEntity(yearMonthJalali))
            }
            val countFa = PersianCurrencyEngine.toPersianDigits(currentSuggestions.size.toString())
            _celebrationMessage.value =
                "$countFa الگوی تکراری به‌صورت خودکار به قبوض دوره‌ای اضافه شد و پیش‌بینی بلندمدت به‌روزرسانی گردید ✨"
            com.example.notification.RecurringPatternAutomationManager.enqueueImmediateDatabasePatternScan(
                getApplication()
            )
        }
    }

    fun dismissRecurringPatternSuggestion(patternKey: String) {
        repository.dismissRecurringPatternKey(patternKey)
        showToast("این پیشنهاد نادیده گرفته شد؛ هر زمان می‌توانید از دکمه بازگردانی آن را برگردانید.")
    }

    fun restoreDismissedRecurringPatterns() {
        repository.restoreAllDismissedRecurringPatterns()
        showToast("پیشنهادهای ردشده بازگردانی شدند و اسکن خودکار به‌روز شد.")
    }

    fun toggleRecurringBillAutoDeduct(billId: Long, autoDeduct: Boolean) {
        viewModelScope.launch {
            repository.setRecurringBillAutoDeduct(billId, autoDeduct)
            showToast(
                if (autoDeduct) {
                    "کسر خودکار این قبض از بودجه پیش‌بینی‌شده فعال شد."
                } else {
                    "کسر خودکار این قبض از بودجه پیش‌بینی‌شده غیرفعال شد."
                }
            )
        }
    }

    fun toggleRecurringBillActive(billId: Long, active: Boolean) {
        viewModelScope.launch {
            repository.setRecurringBillActive(billId, active)
            showToast(
                if (active) {
                    "قبض/اشتراک مجدداً فعال شد."
                } else {
                    "قبض/اشتراک موقتاً معلق شد و از بودجه این ماه کسر نمی‌شود."
                }
            )
        }
    }

    fun toggleRecurringBillPaidForMonth(billId: Long, yearMonthJalali: String, markPaid: Boolean) {
        viewModelScope.launch {
            repository.setRecurringBillPaidForMonth(
                billId = billId,
                yearMonthJalali = if (markPaid) yearMonthJalali else ""
            )
            showToast(
                if (markPaid) {
                    "پرداخت این قبض برای ماه $yearMonthJalali ثبت شد."
                } else {
                    "وضعیت پرداخت قبض برای ماه $yearMonthJalali به «در انتظار پرداخت» تغییر یافت."
                }
            )
        }
    }

    fun deleteRecurringBill(billId: Long) {
        viewModelScope.launch {
            repository.deleteRecurringBillById(billId)
            showToast("قبض/اشتراک ماهانه حذف شد و بودجه خالص به‌روزرسانی گردید.")
        }
    }

    fun createStarterRecurringBills(yearMonthJalali: String) {
        viewModelScope.launch {
            val starter = com.example.domain.RecurringMonthlyBillsEngine.buildStarterRecurringBills(
                todayJalali = JalaliCalendarEngine.todayJalali(),
                currentYearMonthJalali = yearMonthJalali
            )
            repository.insertRecurringBillsBatch(starter)
            showToast("قبوض و اشتراک‌های نمونه (اجاره، اینترنت، شارژ و اشتراک‌ها) ایجاد و از بودجه کسر شدند.")
        }
    }

    fun updateConnectivityPrivacyPolicy(
        transform: (ConnectivityPrivacyPolicy) -> ConnectivityPrivacyPolicy
    ) {
        val previous = repository.preferencesState.value.connectivityPrivacy
        var updatedPolicy = previous
        repository.updatePreferences { prefs ->
            updatedPolicy = transform(prefs.connectivityPrivacy)
            prefs.copy(connectivityPrivacy = updatedPolicy)
        }

        if (previous.hideAmountsInWidget != updatedPolicy.hideAmountsInWidget) {
            repository.refreshHomeWidgets()
        }

        CloudBackupWorkScheduler.syncPeriodicSchedule(
            context = getApplication(),
            policy = updatedPolicy,
            inputs = repository.preferencesState.value.onlineInputs
        )

        val today = JalaliCalendarEngine.todayJalali()
        if (!ConnectivityPrivacyEngine.effectiveAiTipsEnabled(updatedPolicy)) {
            dailyAiTipJob?.cancel()
            val gate = ConnectivityPrivacyEngine.evaluateAiTipAccess(
                policy = updatedPolicy,
                isNetworkAvailable = true,
                isWifiConnected = true,
                todayJalali = today
            )
            val reason = (gate as? OnlineFeatureGateDecision.Blocked)?.messageFa
                ?: "دسترسی آنلاین در تنظیمات «اتصال و حریم خصوصی» غیرفعال است."
            _dailyAiTipState.value = DailyAiTipUiState.OfflineDisabled(reason)
        } else if (_dailyAiTipState.value is DailyAiTipUiState.OfflineDisabled) {
            val cached = repository.loadCachedDailyAiTip()
            _dailyAiTipState.value = if (
                DailyAiFinancialTipEngine.isCacheValidForToday(cached, today) && cached != null
            ) {
                DailyAiTipUiState.Success(tip = cached, isCachedFromToday = true)
            } else {
                DailyAiTipUiState.Idle
            }
        }
    }

    fun resetConnectivityPrivacyToStrictOffline() {
        dailyAiTipJob?.cancel()
        cloudSyncObserverJob?.cancel()
        _isCloudSyncRunning.value = false
        CloudBackupWorkScheduler.cancelAllCloudSyncWork(getApplication())
        repository.clearCachedDailyAiTip()
        repository.updatePreferences { prefs ->
            prefs.copy(connectivityPrivacy = ConnectivityPrivacyEngine.defaultOfflinePolicy())
        }
        repository.refreshHomeWidgets()
        _dailyAiTipState.value = DailyAiTipUiState.OfflineDisabled(
            "حالت کاملاً آفلاین بازنشانی شد. تمام دسترسی‌های آنلاین غیرفعال هستند."
        )
        showToast("حالت کاملاً آفلاین فعال شد و تمام دسترسی‌های آنلاین غیرفعال گردید.")
    }

    fun clearOnlineAiCacheOnly() {
        repository.clearCachedDailyAiTip()
        val policy = repository.preferencesState.value.connectivityPrivacy
        if (ConnectivityPrivacyEngine.effectiveAiTipsEnabled(policy)) {
            _dailyAiTipState.value = DailyAiTipUiState.Idle
        }
        showToast("حافظه موقت تحلیل‌های آنلاین با موفقیت پاکسازی شد.")
    }

    fun saveOnlineAiInputs(
        providerMode: AiProviderMode,
        endpointUrl: String,
        modelName: String,
        apiKey: String
    ) {
        val candidate = repository.preferencesState.value.onlineInputs.copy(
            aiProviderMode = providerMode,
            customAiEndpointUrl = endpointUrl.trim(),
            customAiModelName = modelName.trim(),
            customAiApiKey = apiKey.trim()
        )
        val validation = ConnectivityPrivacyEngine.validateAiInputs(candidate)
        if (!validation.isValid) {
            showToast(validation.errorFa ?: "ورودی‌های سرویس هوش مصنوعی معتبر نیست.")
            return
        }
        repository.updatePreferences { prefs ->
            prefs.copy(onlineInputs = candidate)
        }
        if (ConnectivityPrivacyEngine.effectiveAiTipsEnabled(repository.preferencesState.value.connectivityPrivacy)) {
            _dailyAiTipState.value = DailyAiTipUiState.Idle
        }
        showToast("تنظیمات و ورودی‌های سرویس هوش مصنوعی با امنیت کامل ذخیره شد.")
    }

    fun saveCloudSyncInputs(
        endpointUrl: String,
        authToken: String,
        workspaceLabel: String
    ) {
        val candidate = repository.preferencesState.value.onlineInputs.copy(
            cloudSyncEndpointUrl = endpointUrl.trim(),
            cloudSyncAuthToken = authToken.trim(),
            cloudSyncWorkspaceLabel = workspaceLabel.trim()
        )
        val validation = ConnectivityPrivacyEngine.validateCloudSyncInputs(candidate)
        if (!validation.isValid) {
            showToast(validation.errorFa ?: "ورودی‌های سرور همگام‌سازی ابری معتبر نیست.")
            return
        }
        repository.updatePreferences { prefs ->
            prefs.copy(onlineInputs = candidate)
        }
        CloudBackupWorkScheduler.syncPeriodicSchedule(
            context = getApplication(),
            policy = repository.preferencesState.value.connectivityPrivacy,
            inputs = candidate
        )
        showToast("آدرس سرور و توکن همگام‌سازی ابری به صورت رمزنگاری‌شده ذخیره شد.")
    }

    fun clearStoredOnlineSecrets() {
        cloudSyncObserverJob?.cancel()
        _isCloudSyncRunning.value = false
        CloudBackupWorkScheduler.cancelAllCloudSyncWork(getApplication())
        repository.clearStoredOnlineSecrets()
        showToast("تمامی کلیدهای API و توکن‌های ذخیره‌شده به صورت ایمن پاک شدند.")
    }

    fun triggerCloudBackupSyncNow() {
        if (_isCloudSyncRunning.value) return
        val prefs = repository.preferencesState.value
        val (hasNetwork, isWifi) = readDeviceNetworkState()
        val gate = ConnectivityPrivacyEngine.evaluateCloudSyncAccess(
            policy = prefs.connectivityPrivacy,
            inputs = prefs.onlineInputs,
            isNetworkAvailable = hasNetwork,
            isWifiConnected = isWifi
        )
        if (gate is OnlineFeatureGateDecision.Blocked) {
            showToast(gate.messageFa)
            return
        }

        val appCtx = getApplication<Application>()
        val workId = CloudBackupWorkScheduler.enqueueOneTimeBackupSync(
            context = appCtx,
            wifiOnly = prefs.connectivityPrivacy.wifiOnlyForOnlineFeatures
        )

        cloudSyncObserverJob?.cancel()
        cloudSyncObserverJob = viewModelScope.launch {
            _isCloudSyncRunning.value = true
            try {
                WorkManager.getInstance(appCtx)
                    .getWorkInfoByIdFlow(workId)
                    .collect { info ->
                        if (info == null) return@collect
                        when (info.state) {
                            WorkInfo.State.SUCCEEDED -> {
                                val lastSync = info.outputData.getString(
                                    CloudBackupWorkScheduler.OUT_LAST_SYNC_JALALI
                                )
                                if (!lastSync.isNullOrBlank()) {
                                    repository.updatePreferences { current ->
                                        current.copy(
                                            onlineInputs = current.onlineInputs.copy(
                                                lastCloudSyncJalali = lastSync
                                            )
                                        )
                                    }
                                }
                                val msg = info.outputData.getString(
                                    CloudBackupWorkScheduler.OUT_MESSAGE_FA
                                ) ?: "پشتیبان کامل با موفقیت به سرور اختصاصی شما ارسال و همگام‌سازی شد."
                                showToast(msg)
                                _isCloudSyncRunning.value = false
                                throw CancellationException("Cloud sync work finished")
                            }

                            WorkInfo.State.FAILED -> {
                                val msg = info.outputData.getString(
                                    CloudBackupWorkScheduler.OUT_MESSAGE_FA
                                ) ?: "ارسال پشتیبان به سرور ابری ناموفق بود. آدرس سرور و اتصال را بررسی کنید."
                                showToast(msg)
                                _isCloudSyncRunning.value = false
                                throw CancellationException("Cloud sync work failed")
                            }

                            WorkInfo.State.CANCELLED -> {
                                _isCloudSyncRunning.value = false
                                throw CancellationException("Cloud sync work cancelled")
                            }

                            else -> Unit
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(AI_TIP_TAG, "CloudBackupSyncWorker observation failed", e)
                showToast("زمان‌بندی همگام‌سازی ابری با خطا مواجه شد.")
            } finally {
                _isCloudSyncRunning.value = false
            }
        }
    }

    fun addCalendarEvent(
        title: String,
        eventType: EventType,
        dateJalali: String,
        amountToman: Long = 0L,
        obligationId: Long? = null,
        counterpartyName: String = "",
        notes: String = ""
    ) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return
        viewModelScope.launch {
            repository.saveCalendarEvent(
                EventEntity(
                    title = trimmedTitle,
                    eventType = eventType.name,
                    dateJalali = JalaliCalendarEngine.normalizeJalaliDate(dateJalali),
                    amountToman = amountToman.coerceAtLeast(0L),
                    isCompleted = false,
                    obligationId = obligationId,
                    counterpartyName = counterpartyName.trim(),
                    notes = notes.trim(),
                    createdAtJalali = JalaliCalendarEngine.todayJalali()
                )
            )
            showToast("رویداد «$trimmedTitle» در تقویم شمسی ثبت شد.")
        }
    }

    fun toggleCalendarEventCompleted(eventId: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleCalendarEventCompleted(eventId, completed)
            if (completed) {
                showToast("رویداد به عنوان تکمیل‌شده علامت‌گذاری شد.")
            }
        }
    }

    fun deleteCalendarEvent(eventId: Long) {
        viewModelScope.launch {
            repository.deleteCalendarEventById(eventId)
            showToast("رویداد از تقویم حذف شد.")
        }
    }

    companion object {
        private const val AI_TIP_TAG = "TarazinoAiTipVM"
    }
}
