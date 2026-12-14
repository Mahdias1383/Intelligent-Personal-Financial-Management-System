package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.domain.DebtPayoffProgressTrackerEngine
import com.example.domain.DebtPriorityConfig
import com.example.domain.DebtPriorityRulesEngine
import com.example.domain.ForeignCurrencyTransactionEngine
import com.example.domain.ForeignDebtCurrency
import com.example.domain.ForeignTransactionKind
import com.example.domain.OfflineCurrencyDebtConverterEngine
import com.example.domain.PartialPaymentAllocationPlan
import com.example.domain.RecordedForeignTransactionRecord
import com.example.domain.TransactionCustomTagEngine
import com.example.domain.TransactionCustomTagState
import com.example.domain.TransactionLabelTag
import com.example.widget.TarazinoQuickAddExpenseButtonWidgetProvider
import com.example.widget.TarazinoQuickLogWidgetProvider
import android.net.Uri
import androidx.room.withTransaction
import com.example.core.BackupRestoreRecordCounts
import com.example.core.EncryptedBackupErrorReason
import com.example.core.EncryptedBackupException
import com.example.core.EncryptedLocalBackupCrypto
import com.example.core.LocalBackupFileEntry
import com.example.core.LocalEncryptedBackupStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class TarazinoThemeMode(val labelFa: String) {
    OBSIDIAN_EMERALD_DARK("زمرد شب"),
    HIGH_CONTRAST_NIGHT_DARK("تاریک پُرکنتراست شبانه"),
    ALABASTER_LIGHT("مروارید صبح (فیروزه تیره)"),
    PERSIAN_TURQUOISE_LIGHT("فیروزه بهار"),
    DEEP_SAPPHIRE("اقیانوس کبود"),
    MIDNIGHT_GOLD("شبِ طلایی"),
    VELVET_AMETHYST("ارغوان مخملی")
}

enum class FontScalePreset(val labelFa: String, val scaleFactor: Float) {
    SMALL("کوچک", 0.90f),
    STANDARD("استاندارد", 1.0f),
    LARGE("بزرگ و خوانا", 1.12f)
}

data class UserPreferencesState(
    val themeMode: TarazinoThemeMode = TarazinoThemeMode.OBSIDIAN_EMERALD_DARK,
    val followSystemDarkMode: Boolean = false,
    val preferredDarkThemeMode: TarazinoThemeMode = TarazinoThemeMode.OBSIDIAN_EMERALD_DARK,
    val preferredLightThemeMode: TarazinoThemeMode = TarazinoThemeMode.ALABASTER_LIGHT,
    val currencyUnit: CurrencyUnit = CurrencyUnit.TOMAN,
    val fontScale: FontScalePreset = FontScalePreset.STANDARD,
    val monthlyIncomeToman: Long = 0L,
    val livingExpensePercent: Int = 50,
    val alertAdvanceDays: Int = 7,
    val monthlySavingsGoalTitle: String = "هدف پس‌انداز ماهانه",
    val monthlySavingsTargetToman: Long = 0L,
    val monthlySavingsSavedToman: Long = 0L,
    val privacyMaskEnabled: Boolean = false,
    val pinHash: String = "",
    val pinLength: Int = 4,
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 1, // 0 = immediate on background, 1 = 1 min, 5 = 5 min, 15 = 15 min
    val pinFailedAttempts: Int = 0,
    val pinLockoutUntilEpochMs: Long = 0L,
    val recoveryQuestion: String = "نام اولین مدرسه یا شهر محل تولد شما چیست؟",
    val recoveryAnswerHash: String = "",
    val hasCompletedGuidedTour: Boolean = false,
    val isInitialSeedDone: Boolean = false,
    val autoPaymentScheduleEnabled: Boolean = false,
    val preferredAutoPayDayOfMonth: Int = 0,
    val preferredSecondaryPayDayOfMonth: Int = 0,
    val dashboardLayoutConfig: com.example.domain.DashboardLayoutConfig =
        com.example.domain.DashboardLayoutGridEngine.defaultConfig(),
    val connectivityPrivacy: com.example.domain.ConnectivityPrivacyPolicy =
        com.example.domain.ConnectivityPrivacyEngine.defaultOfflinePolicy(),
    val onlineInputs: com.example.domain.OnlineServiceInputsState =
        com.example.domain.ConnectivityPrivacyEngine.defaultOnlineInputs()
)

class TarazinoRepository(
    context: Context,
    private val dao: TarazinoDao,
    private val isSampleDataEnabled: Boolean = BuildConfig.ENABLE_SAMPLE_DATA && BuildConfig.DEBUG,
    private val database: TarazinoDatabase? = null
) {
    private val appContext = context.applicationContext
    private val prefs = context.getSharedPreferences("tarazino_prefs_v1", Context.MODE_PRIVATE)
    private val secretVault = com.example.core.LocalSecretVault(appContext)
    private val encryptedBackupStorage = LocalEncryptedBackupStorageManager(appContext)
    @Volatile
    private var cachedRecurringRawAndItems: Pair<String?, List<com.example.domain.RecurringCashflowItem>>? = null

    private val _preferencesState = MutableStateFlow(loadPreferences())
    val preferencesState: StateFlow<UserPreferencesState> = _preferencesState.asStateFlow()

    val counterpartiesFlow: Flow<List<CounterpartyEntity>> = dao.observeAllCounterparties()
    val obligationsFlow: Flow<List<ObligationEntity>> = dao.observeAllObligations()
    val installmentsFlow: Flow<List<InstallmentEntity>> = dao.observeAllInstallments()
    val subRecordsFlow: Flow<List<LedgerSubRecordEntity>> = dao.observeAllSubRecords()
    val eventsFlow: Flow<List<EventEntity>> = dao.observeAllEvents()
    val monthlyMilestoneExpenseTrendsFlow: Flow<List<MonthlyMilestoneExpenseAggregate>> =
        dao.observeMonthlyMilestoneExpenseTrends()
    val budgetCategoriesFlow: Flow<List<BudgetCategoryEntity>> = dao.observeAllBudgetCategories()
    val savingsGoalsFlow: Flow<List<SavingsGoalEntity>> = dao.observeAllSavingsGoals()
    val recurringBillsFlow: Flow<List<RecurringBillEntity>> = dao.observeAllRecurringBills()
    val debtPayoffGoalsFlow: Flow<List<DebtPayoffGoalEntity>> = dao.observeAllDebtPayoffGoals()
    val netWorthSnapshotsFlow: Flow<List<NetWorthSnapshotEntity>> = dao.observeAllNetWorthSnapshots()
    val loanCategoriesFlow: Flow<List<LoanCategoryEntity>> = dao.observeAllLoanCategories()
        .map { persisted -> com.example.domain.LoanCustomCategoryEngine.resolveEffectiveCategories(persisted) }

    private val _manualFxRatesState = MutableStateFlow(
        OfflineCurrencyDebtConverterEngine.deserializeRatesFromJson(
            prefs.getString("offline_manual_fx_rates_json_v1", null)
        )
    )
    val manualFxRatesState: StateFlow<Map<ForeignDebtCurrency, Long>> = _manualFxRatesState.asStateFlow()

    private val _foreignTransactionsState = MutableStateFlow(
        ForeignCurrencyTransactionEngine.deserializeTransactions(
            prefs.getString("recorded_foreign_transactions_v1", null)
        )
    )
    val foreignTransactionsState: StateFlow<List<RecordedForeignTransactionRecord>> =
        _foreignTransactionsState.asStateFlow()

    fun updateManualExchangeRate(currency: ForeignDebtCurrency, rateToman: Long) {
        val safeRate = rateToman.coerceAtLeast(1L)
        val updated = _manualFxRatesState.value.toMutableMap().apply {
            put(currency, safeRate)
        }
        _manualFxRatesState.value = updated
        prefs.edit()
            .putString(
                "offline_manual_fx_rates_json_v1",
                OfflineCurrencyDebtConverterEngine.serializeRatesToJson(updated)
            )
            .apply()
    }

    private val _debtPriorityConfigState = MutableStateFlow(
        DebtPriorityRulesEngine.deserializeConfig(
            prefs.getString("debt_priority_rules_config_v1", null)
        )
    )
    val debtPriorityConfigState: StateFlow<DebtPriorityConfig> =
        _debtPriorityConfigState.asStateFlow()

    fun saveDebtPriorityConfig(config: DebtPriorityConfig) {
        val sanitized = config.copy(
            hybridInterestWeightPercent = config.hybridInterestWeightPercent.coerceIn(0, 100),
            quickWinThresholdToman = config.quickWinThresholdToman.coerceAtLeast(1_000_000L),
            highAprThresholdPercent = config.highAprThresholdPercent.coerceIn(1.0, 100.0)
        )
        _debtPriorityConfigState.value = sanitized
        prefs.edit()
            .putString(
                "debt_priority_rules_config_v1",
                DebtPriorityRulesEngine.serializeConfig(sanitized)
            )
            .apply()
    }

    fun resetDebtPriorityConfig() {
        saveDebtPriorityConfig(DebtPriorityConfig())
    }

    private val _transactionTagState = MutableStateFlow(
        TransactionCustomTagEngine.deserializeState(
            prefs.getString("transaction_custom_tags_state_v1", null)
        )
    )

    private val _dismissedRecurringPatternKeys = MutableStateFlow(
        com.example.domain.RecurringTransactionPatternDetectionEngine.deserializeDismissedKeys(
            prefs.getString(
                com.example.notification.RecurringPatternAutomationManager.KEY_DISMISSED_PATTERNS,
                null
            )
        )
    )
    val dismissedRecurringPatternKeysState: StateFlow<Set<String>> =
        _dismissedRecurringPatternKeys.asStateFlow()

    fun dismissRecurringPatternKey(patternKey: String) {
        val cleanKey = patternKey.trim()
        if (cleanKey.isEmpty()) return
        val updated = _dismissedRecurringPatternKeys.value + cleanKey
        _dismissedRecurringPatternKeys.value = updated
        prefs.edit()
            .putString(
                com.example.notification.RecurringPatternAutomationManager.KEY_DISMISSED_PATTERNS,
                com.example.domain.RecurringTransactionPatternDetectionEngine.serializeDismissedKeys(updated)
            )
            .apply()
    }

    fun restoreAllDismissedRecurringPatterns() {
        _dismissedRecurringPatternKeys.value = emptySet()
        prefs.edit()
            .remove(com.example.notification.RecurringPatternAutomationManager.KEY_DISMISSED_PATTERNS)
            .apply()
    }

    // =========================================================================
    // GAMIFIED DEBT PAYOFF ACHIEVEMENT BADGES PERSISTENCE
    // =========================================================================
    private val _achievementUnlockedDatesState = MutableStateFlow(
        com.example.domain.DebtAchievementBadgeEngine.deserializeUnlockedDatesMap(
            prefs.getString("debt_achievement_unlocked_dates_v1", null)
        )
    )
    val achievementUnlockedDatesState: StateFlow<Map<String, String>> =
        _achievementUnlockedDatesState.asStateFlow()

    private val _achievementAcknowledgedIdsState = MutableStateFlow(
        com.example.domain.DebtAchievementBadgeEngine.deserializeAcknowledgedIds(
            prefs.getString("debt_achievement_acknowledged_ids_v1", null)
        )
    )
    val achievementAcknowledgedIdsState: StateFlow<Set<String>> =
        _achievementAcknowledgedIdsState.asStateFlow()

    fun hasInitializedAchievementBaseline(): Boolean =
        prefs.getBoolean("debt_achievement_baseline_initialized_v1", false)

    fun markAchievementBaselineInitialized() {
        prefs.edit()
            .putBoolean("debt_achievement_baseline_initialized_v1", true)
            .apply()
    }

    fun recordUnlockedAchievementBadges(
        badgeIds: Collection<String>,
        unlockedDateJalali: String,
        alsoAcknowledge: Boolean = false
    ) {
        if (badgeIds.isEmpty()) return
        val updatedDates = _achievementUnlockedDatesState.value.toMutableMap()
        var datesChanged = false
        badgeIds.forEach { id ->
            if (id.isNotBlank() && !updatedDates.containsKey(id)) {
                updatedDates[id] = unlockedDateJalali
                datesChanged = true
            }
        }
        val editor = prefs.edit()
        if (datesChanged) {
            _achievementUnlockedDatesState.value = updatedDates
            editor.putString(
                "debt_achievement_unlocked_dates_v1",
                com.example.domain.DebtAchievementBadgeEngine.serializeUnlockedDatesMap(updatedDates)
            )
        }
        if (alsoAcknowledge) {
            val updatedAck = _achievementAcknowledgedIdsState.value + badgeIds.filter { it.isNotBlank() }
            if (updatedAck.size != _achievementAcknowledgedIdsState.value.size) {
                _achievementAcknowledgedIdsState.value = updatedAck
                editor.putString(
                    "debt_achievement_acknowledged_ids_v1",
                    com.example.domain.DebtAchievementBadgeEngine.serializeAcknowledgedIds(updatedAck)
                )
            }
        }
        editor.apply()
    }

    fun acknowledgeAchievementBadges(badgeIds: Collection<String>) {
        if (badgeIds.isEmpty()) return
        val updatedAck = _achievementAcknowledgedIdsState.value + badgeIds.filter { it.isNotBlank() }
        _achievementAcknowledgedIdsState.value = updatedAck
        prefs.edit()
            .putString(
                "debt_achievement_acknowledged_ids_v1",
                com.example.domain.DebtAchievementBadgeEngine.serializeAcknowledgedIds(updatedAck)
            )
            .apply()
    }

    val transactionTagState: StateFlow<TransactionCustomTagState> =
        _transactionTagState.asStateFlow()

    private fun persistTransactionTagState(state: TransactionCustomTagState) {
        _transactionTagState.value = state
        prefs.edit()
            .putString(
                "transaction_custom_tags_state_v1",
                TransactionCustomTagEngine.serializeState(state)
            )
            .apply()
    }

    fun createCustomTransactionTag(name: String, colorHex: Long): TransactionLabelTag? {
        val createdPair = TransactionCustomTagEngine.createCustomTag(
            currentState = _transactionTagState.value,
            rawName = name,
            colorHex = colorHex
        ) ?: return null
        persistTransactionTagState(createdPair.first)
        return createdPair.second
    }

    fun deleteCustomTransactionTag(tagId: String) {
        persistTransactionTagState(
            TransactionCustomTagEngine.deleteCustomTag(_transactionTagState.value, tagId)
        )
    }

    fun toggleTransactionTag(transactionKey: String, tagId: String) {
        persistTransactionTagState(
            TransactionCustomTagEngine.toggleTagOnTransaction(
                _transactionTagState.value,
                transactionKey,
                tagId
            )
        )
    }

    fun setTransactionTags(transactionKey: String, tagIds: List<String>) {
        persistTransactionTagState(
            TransactionCustomTagEngine.assignTagsToTransaction(
                _transactionTagState.value,
                transactionKey,
                tagIds
            )
        )
    }

    fun resetManualExchangeRate(currency: ForeignDebtCurrency) {
        updateManualExchangeRate(currency, currency.defaultManualRateToman)
    }

    fun observeEventsForJalaliMonth(year: Int, month: Int): Flow<List<EventEntity>> {
        return dao.observeEventsForMonth(JalaliCalendarEngine.formatMonthPrefix(year, month))
    }

    private fun loadPreferences(): UserPreferencesState {
        if (!isSampleDataEnabled &&
            !prefs.getBoolean("is_clean_release_purged_v1", false)
        ) {
            val hadLegacyAutoSeed = prefs.getBoolean("is_initial_seed_v2_done", false) &&
                !prefs.getBoolean("is_user_manual_demo_seed", false)
            if (hadLegacyAutoSeed || !prefs.contains("is_initial_seed_v2_done")) {
                prefs.edit()
                    .putLong("monthly_income_toman", 0L)
                    .putLong("monthly_savings_target_toman", 0L)
                    .putLong("monthly_savings_saved_toman", 0L)
                    .putString("recurring_non_loan_cashflow_items_v1", "EMPTY")
                    .putString("offline_fx_debt_positions_v1", "EMPTY")
                    .remove("historical_income_cycles_v1")
                    .remove("debt_category_tag_overrides_v1")
                    .remove("daily_ai_financial_tip_cache_v1")
                    .apply()
            }
        }

        val themeName = prefs.getString("theme_mode", TarazinoThemeMode.OBSIDIAN_EMERALD_DARK.name)
            ?: TarazinoThemeMode.OBSIDIAN_EMERALD_DARK.name
        val preferredDarkName = prefs.getString("preferred_dark_theme_mode", TarazinoThemeMode.OBSIDIAN_EMERALD_DARK.name)
            ?: TarazinoThemeMode.OBSIDIAN_EMERALD_DARK.name
        val preferredLightName = prefs.getString("preferred_light_theme_mode", TarazinoThemeMode.ALABASTER_LIGHT.name)
            ?: TarazinoThemeMode.ALABASTER_LIGHT.name
        val unitName = prefs.getString("currency_unit", CurrencyUnit.TOMAN.name)
            ?: CurrencyUnit.TOMAN.name
        val fontName = prefs.getString("font_scale", FontScalePreset.STANDARD.name)
            ?: FontScalePreset.STANDARD.name

        return UserPreferencesState(
            themeMode = runCatching { TarazinoThemeMode.valueOf(themeName) }
                .getOrDefault(TarazinoThemeMode.OBSIDIAN_EMERALD_DARK),
            followSystemDarkMode = prefs.getBoolean("follow_system_dark_mode", false),
            preferredDarkThemeMode = runCatching { TarazinoThemeMode.valueOf(preferredDarkName) }
                .getOrDefault(TarazinoThemeMode.OBSIDIAN_EMERALD_DARK),
            preferredLightThemeMode = runCatching { TarazinoThemeMode.valueOf(preferredLightName) }
                .getOrDefault(TarazinoThemeMode.ALABASTER_LIGHT),
            currencyUnit = runCatching { CurrencyUnit.valueOf(unitName) }
                .getOrDefault(CurrencyUnit.TOMAN),
            fontScale = runCatching { FontScalePreset.valueOf(fontName) }
                .getOrDefault(FontScalePreset.STANDARD),
            monthlyIncomeToman = prefs.getLong("monthly_income_toman", 0L),
            livingExpensePercent = prefs.getInt("living_expense_percent", 50),
            alertAdvanceDays = prefs.getInt("alert_advance_days", 7),
            monthlySavingsGoalTitle = prefs.getString(
                "monthly_savings_goal_title",
                "هدف پس‌انداز ماهانه"
            ) ?: "هدف پس‌انداز ماهانه",
            monthlySavingsTargetToman = prefs.getLong("monthly_savings_target_toman", 0L),
            monthlySavingsSavedToman = prefs.getLong("monthly_savings_saved_toman", 0L),
            privacyMaskEnabled = prefs.getBoolean("privacy_mask_enabled", false),
            pinHash = prefs.getString("pin_hash", "") ?: "",
            pinLength = prefs.getInt("pin_length", 4),
            biometricEnabled = prefs.getBoolean("biometric_enabled", false),
            autoLockMinutes = prefs.getInt("auto_lock_minutes", 1),
            pinFailedAttempts = prefs.getInt("pin_failed_attempts_v1", 0),
            pinLockoutUntilEpochMs = prefs.getLong("pin_lockout_until_ms_v1", 0L),
            recoveryQuestion = prefs.getString(
                "recovery_question",
                "نام اولین مدرسه یا شهر محل تولد شما چیست؟"
            ) ?: "نام اولین مدرسه یا شهر محل تولد شما چیست؟",
            recoveryAnswerHash = prefs.getString("recovery_answer_hash", "") ?: "",
            hasCompletedGuidedTour = prefs.getBoolean("has_completed_guided_tour", false),
            isInitialSeedDone = prefs.getBoolean("is_initial_seed_done", false),
            autoPaymentScheduleEnabled = prefs.getBoolean("auto_payment_schedule_enabled", false),
            preferredAutoPayDayOfMonth = prefs.getInt("preferred_auto_pay_day_of_month", 0),
            preferredSecondaryPayDayOfMonth = prefs.getInt("preferred_secondary_pay_day_of_month", 0),
            dashboardLayoutConfig = com.example.domain.DashboardLayoutGridEngine.deserializeConfig(
                prefs.getString("dashboard_layout_grid_v1", null)
            ),
            connectivityPrivacy = com.example.domain.ConnectivityPrivacyEngine.deserializePolicy(
                prefs.getString("connectivity_privacy_policy_v1", null)
            ),
            onlineInputs = com.example.domain.OnlineServiceInputsState(
                aiProviderMode = runCatching {
                    com.example.domain.AiProviderMode.valueOf(
                        prefs.getString(
                            "online_ai_provider_mode_v1",
                            com.example.domain.AiProviderMode.FIREBASE_AI_BUILTIN.name
                        ) ?: com.example.domain.AiProviderMode.FIREBASE_AI_BUILTIN.name
                    )
                }.getOrDefault(com.example.domain.AiProviderMode.FIREBASE_AI_BUILTIN),
                customAiEndpointUrl = prefs.getString("online_ai_endpoint_url_v1", "") ?: "",
                customAiModelName = prefs.getString("online_ai_model_name_v1", "") ?: "",
                customAiApiKey = secretVault.readSecret(com.example.core.LocalSecretVault.KEY_CUSTOM_AI_API_KEY),
                cloudSyncEndpointUrl = prefs.getString("online_cloud_endpoint_url_v1", "") ?: "",
                cloudSyncAuthToken = secretVault.readSecret(com.example.core.LocalSecretVault.KEY_CLOUD_SYNC_AUTH_TOKEN),
                cloudSyncWorkspaceLabel = prefs.getString("online_cloud_workspace_label_v1", "") ?: "",
                lastCloudSyncJalali = prefs.getString("online_cloud_last_sync_jalali_v1", "") ?: ""
            )
        )
    }

    fun updatePreferences(transform: (UserPreferencesState) -> UserPreferencesState) {
        val previous = _preferencesState.value
        val updated = transform(previous)
        if (updated == previous) return
        prefs.edit()
            .putString("theme_mode", updated.themeMode.name)
            .putBoolean("follow_system_dark_mode", updated.followSystemDarkMode)
            .putString("preferred_dark_theme_mode", updated.preferredDarkThemeMode.name)
            .putString("preferred_light_theme_mode", updated.preferredLightThemeMode.name)
            .putString("currency_unit", updated.currencyUnit.name)
            .putString("font_scale", updated.fontScale.name)
            .putLong("monthly_income_toman", updated.monthlyIncomeToman)
            .putInt("living_expense_percent", updated.livingExpensePercent)
            .putInt("alert_advance_days", updated.alertAdvanceDays)
            .putString("monthly_savings_goal_title", updated.monthlySavingsGoalTitle)
            .putLong("monthly_savings_target_toman", updated.monthlySavingsTargetToman)
            .putLong("monthly_savings_saved_toman", updated.monthlySavingsSavedToman)
            .putBoolean("privacy_mask_enabled", updated.privacyMaskEnabled)
            .putString("pin_hash", updated.pinHash)
            .putInt("pin_length", updated.pinLength)
            .putBoolean("biometric_enabled", updated.biometricEnabled)
            .putInt("auto_lock_minutes", updated.autoLockMinutes)
            .putInt("pin_failed_attempts_v1", updated.pinFailedAttempts)
            .putLong("pin_lockout_until_ms_v1", updated.pinLockoutUntilEpochMs)
            .putString("recovery_question", updated.recoveryQuestion)
            .putString("recovery_answer_hash", updated.recoveryAnswerHash)
            .putBoolean("has_completed_guided_tour", updated.hasCompletedGuidedTour)
            .putBoolean("is_initial_seed_done", updated.isInitialSeedDone)
            .putBoolean("auto_payment_schedule_enabled", updated.autoPaymentScheduleEnabled)
            .putInt("preferred_auto_pay_day_of_month", updated.preferredAutoPayDayOfMonth)
            .putInt("preferred_secondary_pay_day_of_month", updated.preferredSecondaryPayDayOfMonth)
            .putString(
                "dashboard_layout_grid_v1",
                com.example.domain.DashboardLayoutGridEngine.serializeConfig(updated.dashboardLayoutConfig)
            )
            .putString(
                "connectivity_privacy_policy_v1",
                com.example.domain.ConnectivityPrivacyEngine.serializePolicy(updated.connectivityPrivacy)
            )
            .putString("online_ai_provider_mode_v1", updated.onlineInputs.aiProviderMode.name)
            .putString("online_ai_endpoint_url_v1", updated.onlineInputs.customAiEndpointUrl.trim())
            .putString("online_ai_model_name_v1", updated.onlineInputs.customAiModelName.trim())
            .putString("online_cloud_endpoint_url_v1", updated.onlineInputs.cloudSyncEndpointUrl.trim())
            .putString("online_cloud_workspace_label_v1", updated.onlineInputs.cloudSyncWorkspaceLabel.trim())
            .putString("online_cloud_last_sync_jalali_v1", updated.onlineInputs.lastCloudSyncJalali.trim())
            .apply()

        if (updated.onlineInputs.customAiApiKey != previous.onlineInputs.customAiApiKey) {
            secretVault.saveSecret(
                com.example.core.LocalSecretVault.KEY_CUSTOM_AI_API_KEY,
                updated.onlineInputs.customAiApiKey
            )
        }
        if (updated.onlineInputs.cloudSyncAuthToken != previous.onlineInputs.cloudSyncAuthToken) {
            secretVault.saveSecret(
                com.example.core.LocalSecretVault.KEY_CLOUD_SYNC_AUTH_TOKEN,
                updated.onlineInputs.cloudSyncAuthToken
            )
        }
        _preferencesState.value = updated
    }

    fun clearStoredOnlineSecrets() {
        secretVault.clearAllSecrets()
        updatePreferences { prefs ->
            prefs.copy(
                onlineInputs = prefs.onlineInputs.copy(
                    customAiApiKey = "",
                    cloudSyncAuthToken = ""
                )
            )
        }
    }

    fun loadRecurringCashflowItems(): List<com.example.domain.RecurringCashflowItem> {
        val raw = prefs.getString("recurring_non_loan_cashflow_items_v1", null)
        val cached = cachedRecurringRawAndItems
        if (cached != null && cached.first == raw) {
            return cached.second
        }
        val parsed = com.example.domain.RecurringCashflowHealthEngine.deserializeItems(raw)
        cachedRecurringRawAndItems = raw to parsed
        return parsed
    }

    fun loadCachedDailyAiTip(): com.example.domain.DailyFinancialTipResult? {
        val raw = prefs.getString("daily_ai_financial_tip_cache_v1", null)
        return com.example.domain.DailyAiFinancialTipEngine.deserializeCachedTip(raw)
    }

    fun saveCachedDailyAiTip(tip: com.example.domain.DailyFinancialTipResult) {
        val serialized = com.example.domain.DailyAiFinancialTipEngine.serializeCachedTip(tip)
        prefs.edit().putString("daily_ai_financial_tip_cache_v1", serialized).apply()
    }

    fun clearCachedDailyAiTip() {
        prefs.edit().remove("daily_ai_financial_tip_cache_v1").apply()
    }

    fun refreshHomeWidgets() {
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    suspend fun ensureSeedDataLoadedIfFirstLaunch() {
        if (!isSampleDataEnabled) {
            if (!prefs.getBoolean("is_clean_release_purged_v1", false)) {
                val hadLegacyAutoSeed = prefs.getBoolean("is_initial_seed_v2_done", false) &&
                    !prefs.getBoolean("is_user_manual_demo_seed", false)
                if (hadLegacyAutoSeed) {
                    clearAllDataToZero()
                }
                prefs.edit()
                    .putBoolean("is_clean_release_purged_v1", true)
                    .putBoolean("is_initial_seed_v2_done", true)
                    .putBoolean("is_palette_v4_teal_gold_migrated", true)
                    .apply()
                updatePreferences { it.copy(isInitialSeedDone = true) }
            }
            return
        }

        val seedV2Done = prefs.getBoolean("is_initial_seed_v2_done", false)
        if (!seedV2Done) {
            TarazinoDatabase.seedMutex.withLock {
                if (TarazinoDatabase.isDatabaseEmpty(dao)) {
                    SeedDataEngine.populateRealisticIranianSeedData(
                        dao = dao,
                        allowSampleSeed = isSampleDataEnabled
                    )
                }
            }
            prefs.edit()
                .putBoolean("is_initial_seed_v2_done", true)
                .putBoolean("is_palette_v4_teal_gold_migrated", true)
                .apply()
            updatePreferences { it.copy(isInitialSeedDone = true) }
        }
    }

    suspend fun reloadDemoSeedData(): Boolean {
        if (!isSampleDataEnabled) return false
        TarazinoDatabase.seedMutex.withLock {
            SeedDataEngine.populateRealisticIranianSeedData(
                dao = dao,
                allowSampleSeed = isSampleDataEnabled
            )
        }
        prefs.edit()
            .putBoolean("is_user_manual_demo_seed", true)
            .putBoolean("is_clean_release_purged_v1", true)
            .putString(
                "recurring_non_loan_cashflow_items_v1",
                com.example.domain.RecurringCashflowHealthEngine.serializeItems(
                    com.example.domain.RecurringCashflowHealthEngine.defaultSampleRecurringItems()
                )
            )
            .apply()
        updatePreferences {
            it.copy(
                monthlyIncomeToman = 58_000_000L,
                monthlySavingsTargetToman = 8_000_000L,
                monthlySavingsSavedToman = 5_200_000L,
                isInitialSeedDone = true
            )
        }
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
        return true
    }

    suspend fun clearAllDataToZero() {
        dao.clearAllLoanCategories()
        dao.clearAllNetWorthSnapshots()
        dao.clearAllDebtPayoffGoals()
        dao.clearAllRecurringBills()
        dao.clearAllSavingsGoals()
        dao.clearAllBudgetCategories()
        dao.clearAllEvents()
        dao.clearAllInstallments()
        dao.clearAllSubRecords()
        dao.clearAllObligations()
        dao.clearAllCounterparties()
        prefs.edit()
            .putBoolean("is_user_manual_demo_seed", false)
            .putBoolean("is_clean_release_purged_v1", true)
            .putString("recurring_non_loan_cashflow_items_v1", "EMPTY")
            .putString("offline_fx_debt_positions_v1", "EMPTY")
            .remove("historical_income_cycles_v1")
            .remove("debt_category_tag_overrides_v1")
            .remove("daily_ai_financial_tip_cache_v1")
            .apply()
        updatePreferences {
            it.copy(
                monthlyIncomeToman = 0L,
                monthlySavingsTargetToman = 0L,
                monthlySavingsSavedToman = 0L
            )
        }
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    // Counterparty CRUD
    suspend fun saveCounterparty(entity: CounterpartyEntity): Long {
        return if (entity.id == 0L) {
            dao.insertCounterparty(entity)
        } else {
            dao.updateCounterparty(entity)
            entity.id
        }
    }

    suspend fun deleteCounterpartyAndLinkedData(counterpartyId: Long) {
        val linkedObligations = dao.getAllObligationsOnce().filter { it.counterpartyId == counterpartyId }
        for (ob in linkedObligations) {
            dao.deleteEventsByObligation(ob.id)
            dao.deleteInstallmentsByObligation(ob.id)
            dao.deleteSubRecordsByObligation(ob.id)
        }
        dao.deleteObligationsByCounterparty(counterpartyId)
        dao.deleteCounterpartyById(counterpartyId)
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    // Obligation & Installments CRUD
    suspend fun createObligationWithSchedule(
        obligation: ObligationEntity,
        installments: List<InstallmentEntity>,
        initialSubRecords: List<LedgerSubRecordEntity> = emptyList()
    ): Long {
        val obligationId = dao.insertObligation(obligation)
        val linkedInstallments = installments.mapIndexed { idx, item ->
            item.copy(
                obligationId = obligationId,
                installmentNumber = idx + 1
            )
        }
        dao.insertInstallments(linkedInstallments)
        if (initialSubRecords.isNotEmpty()) {
            dao.insertSubRecords(initialSubRecords.map { it.copy(obligationId = obligationId) })
        }

        // Persist corresponding loan due-date events & final payoff milestone into the `events` table
        val persistedInstallments = dao.getInstallmentsForObligation(obligationId)
        val counterpartyName = dao.getAllCounterpartiesOnce()
            .firstOrNull { it.id == obligation.counterpartyId }
            ?.name
            .orEmpty()
        val todayStr = JalaliCalendarEngine.todayJalali()
        val baseEventType = if (obligation.categoryEnum == ObligationCategory.CHECK_OR_BILL) {
            EventType.CHECK_MATURITY
        } else {
            EventType.LOAN_DUE_DATE
        }
        val generatedEvents = persistedInstallments.map { inst ->
            EventEntity(
                title = inst.title.ifBlank { "${obligation.title} - قسط ${inst.installmentNumber}" },
                eventType = baseEventType.name,
                dateJalali = JalaliCalendarEngine.normalizeJalaliDate(inst.dueDateJalali),
                amountToman = inst.effectiveTotalToman,
                isCompleted = inst.statusEnum == InstallmentStatus.PAID,
                obligationId = obligationId,
                installmentId = inst.id,
                counterpartyName = counterpartyName,
                notes = inst.note.ifBlank { obligation.notes },
                createdAtJalali = todayStr
            )
        }.toMutableList()

        val lastInst = persistedInstallments.maxByOrNull { it.dueDateJalali }
        if (lastInst != null && persistedInstallments.size >= 2) {
            generatedEvents.add(
                EventEntity(
                    title = "نقطه عطف تسویه نهایی: ${obligation.title}",
                    eventType = EventType.PAYMENT_MILESTONE.name,
                    dateJalali = JalaliCalendarEngine.normalizeJalaliDate(lastInst.dueDateJalali),
                    amountToman = obligation.netPayableToman,
                    isCompleted = persistedInstallments.all { it.statusEnum == InstallmentStatus.PAID },
                    obligationId = obligationId,
                    installmentId = null,
                    counterpartyName = counterpartyName,
                    notes = "پایان کامل اقساط تعهد ${obligation.title}",
                    createdAtJalali = todayStr
                )
            )
        }
        if (generatedEvents.isNotEmpty()) {
            dao.insertEvents(generatedEvents)
        }

        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
        return obligationId
    }

    suspend fun updateObligation(obligation: ObligationEntity) {
        dao.updateObligation(obligation)
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    suspend fun updateObligationColorTag(
        obligationId: Long,
        ownershipScope: String,
        customTagLabel: String,
        customTagColorHex: Long
    ) {
        dao.updateObligationColorTag(
            obligationId = obligationId,
            ownershipScope = ownershipScope,
            customTagLabel = customTagLabel,
            customTagColorHex = customTagColorHex
        )
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    suspend fun deleteObligation(obligationId: Long) {
        dao.deleteEventsByObligation(obligationId)
        dao.deleteInstallmentsByObligation(obligationId)
        dao.deleteSubRecordsByObligation(obligationId)
        dao.deleteObligationById(obligationId)
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    suspend fun updateInstallment(installment: InstallmentEntity) {
        dao.updateInstallment(installment)
        dao.setEventCompletedByInstallmentId(
            installmentId = installment.id,
            completed = installment.statusEnum == InstallmentStatus.PAID
        )
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    /**
     * Logs a manual partial (or full) payment toward a specific debt obligation:
     * 1. Allocates the amount sequentially across unpaid installments of the target debt.
     * 2. Updates each affected installment and synchronizes linked calendar events.
     * 3. Records an auditable [SubRecordType.PAYMENT] entry in [LedgerSubRecordEntity].
     * 4. Refreshes all home-screen widgets.
     */
    suspend fun logManualPartialPaymentForDebt(
        obligationId: Long,
        paymentAmountToman: Long,
        paymentDateJalali: String = JalaliCalendarEngine.todayJalali(),
        note: String = ""
    ): PartialPaymentAllocationPlan {
        val today = JalaliCalendarEngine.todayJalali()
        val normalizedDate = JalaliCalendarEngine.normalizeJalaliDate(paymentDateJalali.ifBlank { today })
        val existingInstallments = dao.getInstallmentsForObligation(obligationId)
        val plan = DebtPayoffProgressTrackerEngine.planPartialPaymentAllocation(
            obligationId = obligationId,
            obligationInstallments = existingInstallments,
            paymentAmountToman = paymentAmountToman,
            paymentDateJalali = normalizedDate,
            note = note,
            todayJalali = today
        )

        if (plan.appliedAmountToman > 0L) {
            plan.updatedInstallments.forEach { updatedInst ->
                dao.updateInstallment(updatedInst)
                dao.setEventCompletedByInstallmentId(
                    installmentId = updatedInst.id,
                    completed = updatedInst.statusEnum == InstallmentStatus.PAID
                )
            }

            val recordTitle = if (plan.becomesFullyPaidOff) {
                "تسویه نهایی بدهی (ردیاب پیشرفت)"
            } else {
                "پرداخت جزئی بدهی"
            }
            dao.insertSubRecord(
                LedgerSubRecordEntity(
                    obligationId = obligationId,
                    title = recordTitle,
                    dateJalali = normalizedDate,
                    amountToman = plan.appliedAmountToman,
                    recordType = SubRecordType.PAYMENT.name,
                    receiptCode = "PAY-${System.currentTimeMillis() % 100000}",
                    note = note.trim()
                )
            )

            TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
            TarazinoQuickAddExpenseButtonWidgetProvider.requestRefreshAll(appContext)
        }
        return plan
    }

    suspend fun addManualInstallment(installment: InstallmentEntity) {
        val insertedId = dao.insertInstallment(installment)
        val ob = dao.getAllObligationsOnce().firstOrNull { it.id == installment.obligationId }
        val cpName = ob?.let { o ->
            dao.getAllCounterpartiesOnce().firstOrNull { it.id == o.counterpartyId }?.name
        }.orEmpty()
        dao.insertEvent(
            EventEntity(
                title = installment.title.ifBlank { ob?.title ?: "قسط جدید" },
                eventType = EventType.LOAN_DUE_DATE.name,
                dateJalali = JalaliCalendarEngine.normalizeJalaliDate(installment.dueDateJalali),
                amountToman = installment.effectiveTotalToman,
                isCompleted = installment.statusEnum == InstallmentStatus.PAID,
                obligationId = installment.obligationId,
                installmentId = insertedId,
                counterpartyName = cpName,
                notes = installment.note,
                createdAtJalali = JalaliCalendarEngine.todayJalali()
            )
        )
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    suspend fun deleteInstallmentById(installmentId: Long) {
        dao.deleteEventsByInstallmentId(installmentId)
        dao.deleteInstallmentById(installmentId)
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
    }

    // Calendar Events CRUD (Loan Due Dates & Payment Milestones)
    suspend fun saveCalendarEvent(event: EventEntity): Long {
        val normalized = event.copy(
            dateJalali = JalaliCalendarEngine.normalizeJalaliDate(event.dateJalali),
            createdAtJalali = event.createdAtJalali.ifBlank { JalaliCalendarEngine.todayJalali() }
        )
        return if (normalized.id == 0L) {
            dao.insertEvent(normalized)
        } else {
            dao.updateEvent(normalized)
            normalized.id
        }
    }

    suspend fun toggleCalendarEventCompleted(eventId: Long, completed: Boolean) {
        dao.setEventCompleted(eventId, completed)
    }

    suspend fun deleteCalendarEventById(eventId: Long) {
        dao.deleteEventById(eventId)
    }

    // Monthly Budget Categories CRUD
    suspend fun saveBudgetCategory(category: BudgetCategoryEntity): Long {
        val sanitized = category.copy(
            name = category.name.trim(),
            monthlyLimitToman = category.monthlyLimitToman.coerceAtLeast(1L),
            actualSpentToman = category.actualSpentToman.coerceAtLeast(0L),
            createdAtJalali = category.createdAtJalali.ifBlank { JalaliCalendarEngine.todayJalali() }
        )
        return if (sanitized.id == 0L) {
            dao.insertBudgetCategory(sanitized)
        } else {
            dao.updateBudgetCategory(sanitized)
            sanitized.id
        }
    }

    suspend fun insertBudgetCategoriesBatch(categories: List<BudgetCategoryEntity>) {
        if (categories.isNotEmpty()) {
            dao.insertBudgetCategories(categories)
        }
    }

    suspend fun addBudgetCategorySpending(categoryId: Long, deltaToman: Long) {
        dao.addSpendingToBudgetCategory(categoryId, deltaToman)
    }

    suspend fun setBudgetCategorySpent(categoryId: Long, spentToman: Long) {
        dao.setBudgetCategorySpent(categoryId, spentToman.coerceAtLeast(0L))
    }

    suspend fun deleteBudgetCategoryById(categoryId: Long) {
        dao.deleteBudgetCategoryById(categoryId)
    }

    /**
     * Automatically persists an AI-parsed spoken expense into the Room `budget_categories` table
     * for [yearMonthJalali]. Updates existing matching category spending or creates the category if missing.
     */
    suspend fun recordVoiceParsedExpenseToDatabase(
        parsed: com.example.domain.ParsedVoiceExpenseResult,
        yearMonthJalali: String
    ): com.example.domain.VoiceExpenseAutoSavedRecord {
        val targetMonth = yearMonthJalali.ifBlank {
            val today = JalaliCalendarEngine.parseJalali(JalaliCalendarEngine.todayJalali())
            JalaliCalendarEngine.formatMonthPrefix(today.year, today.month)
        }
        val allCategories = dao.getAllBudgetCategoriesOnce()
        val monthCategories = allCategories.filter { it.yearMonthJalali == targetMonth }
        val matchingExisting = monthCategories.firstOrNull {
            it.iconKeyEnum == parsed.categoryIconKey
        } ?: monthCategories.firstOrNull {
            it.name.contains(parsed.categoryNameFa) || parsed.categoryNameFa.contains(it.name)
        }

        val todayStr = JalaliCalendarEngine.todayJalali()
        val voiceNoteLine = "ثبت صوتی ($todayStr): ${parsed.rawTranscript.ifBlank { parsed.expenseTitleFa }}"

        val savedRecord = if (matchingExisting != null) {
            val previousSpent = matchingExisting.actualSpentToman
            val updatedSpent = (previousSpent + parsed.amountToman).coerceAtLeast(0L)
            val mergedNotes = if (matchingExisting.notes.isBlank()) {
                voiceNoteLine
            } else {
                "${matchingExisting.notes}\n$voiceNoteLine".takeLast(320)
            }
            val updatedEntity = matchingExisting.copy(
                actualSpentToman = updatedSpent,
                notes = mergedNotes
            )
            dao.updateBudgetCategory(updatedEntity)
            com.example.domain.VoiceExpenseAutoSavedRecord(
                parsed = parsed,
                updatedCategory = updatedEntity,
                wasNewCategoryCreated = false,
                previousSpentToman = previousSpent
            )
        } else {
            val defaultLimit = when (parsed.categoryIconKey) {
                BudgetCategoryIconKey.HOUSING -> 18_000_000L
                BudgetCategoryIconKey.FOOD -> 10_000_000L
                BudgetCategoryIconKey.TRANSPORT -> 4_000_000L
                BudgetCategoryIconKey.UTILITIES -> 2_500_000L
                BudgetCategoryIconKey.HEALTH -> 4_000_000L
                BudgetCategoryIconKey.SHOPPING -> 6_000_000L
                BudgetCategoryIconKey.ENTERTAINMENT -> 3_500_000L
                BudgetCategoryIconKey.EDUCATION -> 4_000_000L
                BudgetCategoryIconKey.OTHER -> 4_000_000L
            }.coerceAtLeast(parsed.amountToman * 2L)

            val newCategory = BudgetCategoryEntity(
                name = parsed.categoryIconKey.defaultNameFa,
                iconKey = parsed.categoryIconKey.name,
                colorHex = parsed.categoryIconKey.colorHex,
                yearMonthJalali = targetMonth,
                monthlyLimitToman = defaultLimit,
                actualSpentToman = parsed.amountToman.coerceAtLeast(0L),
                notes = voiceNoteLine,
                createdAtJalali = todayStr
            )
            val insertedId = dao.insertBudgetCategory(newCategory)
            val persistedEntity = newCategory.copy(id = insertedId)
            com.example.domain.VoiceExpenseAutoSavedRecord(
                parsed = parsed,
                updatedCategory = persistedEntity,
                wasNewCategoryCreated = true,
                previousSpentToman = 0L
            )
        }

        // Also record an itemized paid expense entry in Room for spending reports, CSV export & recurring pattern analysis
        val existingCps = dao.getAllCounterpartiesOnce()
        val voiceCpId = existingCps.firstOrNull {
            it.name == "هزینه‌های صوتی (میکروفون AI)"
        }?.id ?: saveCounterparty(
            CounterpartyEntity(
                name = "هزینه‌های صوتی (میکروفون AI)",
                category = EntityCategory.PERSON.name,
                avatarColorHex = parsed.categoryIconKey.colorHex,
                createdAtJalali = todayStr
            )
        )
        val cleanTitle = parsed.expenseTitleFa.trim().ifBlank { parsed.categoryNameFa }
        val voiceNote = buildString {
            append("ثبت صوتی هوشمند (${parsed.aiEngineLabelFa}): «${parsed.rawTranscript}»")
            if (parsed.aiReasoningFa.isNotBlank()) {
                append(" • ${parsed.aiReasoningFa}")
            }
        }
        val bundle = com.example.widget.QuickLogWidgetEngine.createQuickExpenseBundle(
            counterpartyId = voiceCpId,
            title = cleanTitle,
            amountToman = parsed.amountToman,
            category = ObligationCategory.PERSONAL_DEBT,
            budgetCategoryIconKey = parsed.categoryIconKey,
            markAsPaidImmediately = true,
            note = voiceNote,
            dateJalali = todayStr
        )
        createObligationWithSchedule(
            obligation = bundle.obligation.copy(trackingOrCheckCode = "VOICE-${System.currentTimeMillis() % 100000}"),
            installments = listOf(bundle.installment.copy(trackingCode = "VOICE-EXP-${System.currentTimeMillis() % 100000}"))
        )

        // Refresh placed home-screen widgets with latest budget totals
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
        com.example.widget.TarazinoQuickAddExpenseButtonWidgetProvider.requestRefreshAll(appContext)

        return savedRecord
    }

    /**
     * Atomically records a quick expense triggered from the Home Screen Quick-Add Button or Widget:
     * 1. Updates/creates the current Jalali month's [BudgetCategoryEntity] spending in Room.
     * 2. Creates a paid/pending ledger obligation + installment record under "هزینه‌های روزمره (ویجت سریع)".
     * 3. Refreshes all placed Home Screen Widgets.
     */
    suspend fun recordQuickExpenseFromHomeScreen(
        title: String,
        amountToman: Long,
        budgetCategoryIconKey: BudgetCategoryIconKey = com.example.widget.QuickLogWidgetEngine.inferBudgetCategoryIconKey(title),
        markAsPaidImmediately: Boolean = true,
        note: String = "",
        dateJalali: String = JalaliCalendarEngine.todayJalali()
    ): String {
        val safeAmount = amountToman.coerceAtLeast(1L)
        val cleanTitle = title.trim().ifBlank { budgetCategoryIconKey.defaultNameFa }

        // 1. Update Monthly Budget Category spending when marked as paid expense
        if (markAsPaidImmediately) {
            val allCategories = dao.getAllBudgetCategoriesOnce()
            val targetCategory = com.example.widget.QuickLogWidgetEngine.buildUpdatedOrNewBudgetCategoryForQuickExpense(
                existingCategories = allCategories,
                title = cleanTitle,
                amountToman = safeAmount,
                selectedIconKey = budgetCategoryIconKey,
                dateJalali = dateJalali
            )
            saveBudgetCategory(targetCategory)
        }

        // 2. Persist ledger record for audit/CSV/history
        val existingCps = dao.getAllCounterpartiesOnce()
        val quickCpId = existingCps.firstOrNull {
            it.name == "هزینه‌های روزمره (ویجت سریع)"
        }?.id ?: saveCounterparty(
            CounterpartyEntity(
                name = "هزینه‌های روزمره (ویجت سریع)",
                category = EntityCategory.PERSON.name,
                avatarColorHex = budgetCategoryIconKey.colorHex,
                createdAtJalali = dateJalali
            )
        )

        val bundle = com.example.widget.QuickLogWidgetEngine.createQuickExpenseBundle(
            counterpartyId = quickCpId,
            title = cleanTitle,
            amountToman = safeAmount,
            category = ObligationCategory.PERSONAL_DEBT,
            budgetCategoryIconKey = budgetCategoryIconKey,
            markAsPaidImmediately = markAsPaidImmediately,
            note = note,
            dateJalali = dateJalali
        )
        createObligationWithSchedule(
            obligation = bundle.obligation,
            installments = listOf(bundle.installment)
        )

        // 3. Refresh all placed Home Screen widgets
        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
        com.example.widget.TarazinoQuickAddExpenseButtonWidgetProvider.requestRefreshAll(appContext)

        return "«$cleanTitle» (${PersianCurrencyEngine.formatAmount(safeAmount)}) در دسته «${budgetCategoryIconKey.defaultNameFa}» ثبت شد."
    }

    /**
     * Records a transaction entered in a foreign currency, automatically converting it into the
     * local currency (Toman) using the user's manually set exchange rate, persisting it into Room
     * (Monthly Budget Categories for expenses + Obligation/Installment ledger), and saving the
     * auditable foreign-currency record with locked entry rate.
     */
    suspend fun recordForeignCurrencyTransaction(
        title: String,
        currency: ForeignDebtCurrency,
        foreignAmount: Double,
        manualRateToman: Long,
        kind: ForeignTransactionKind,
        budgetCategoryIconKey: BudgetCategoryIconKey = BudgetCategoryIconKey.OTHER,
        dateJalali: String = JalaliCalendarEngine.todayJalali(),
        note: String = ""
    ): RecordedForeignTransactionRecord? {
        val normalizedDate = JalaliCalendarEngine.normalizeJalaliDate(dateJalali.ifBlank { JalaliCalendarEngine.todayJalali() })
        val conversion = ForeignCurrencyTransactionEngine.convertTransaction(
            title = title,
            currency = currency,
            foreignAmount = foreignAmount,
            manualRateToman = manualRateToman,
            kind = kind,
            note = note,
            displayUnit = _preferencesState.value.currencyUnit
        )
        if (conversion.convertedAmountToman <= 0L) return null

        // Persist the manually set rate so it stays synced across the app
        updateManualExchangeRate(currency, conversion.manualRateToman)

        // 1. If EXPENSE, update/create current month's local BudgetCategoryEntity spending
        if (kind == ForeignTransactionKind.EXPENSE) {
            val allCategories = dao.getAllBudgetCategoriesOnce()
            val targetCategory = com.example.widget.QuickLogWidgetEngine.buildUpdatedOrNewBudgetCategoryForQuickExpense(
                existingCategories = allCategories,
                title = "${conversion.cleanTitle} (${conversion.formattedForeignAmountFa})",
                amountToman = conversion.convertedAmountToman,
                selectedIconKey = budgetCategoryIconKey,
                dateJalali = normalizedDate
            )
            saveBudgetCategory(targetCategory)
        }

        // 2. Persist converted local-currency record into Room ledger for audit/CSV/portfolio sync
        val fxCounterpartyName = "تراکنش‌های ارزی (مبدل نرخ دستی)"
        val existingCps = dao.getAllCounterpartiesOnce()
        val fxCpId = existingCps.firstOrNull { it.name == fxCounterpartyName }?.id ?: saveCounterparty(
            CounterpartyEntity(
                name = fxCounterpartyName,
                category = EntityCategory.INSTITUTION.name,
                avatarColorHex = currency.accentColorHex,
                createdAtJalali = normalizedDate
            )
        )

        val obligationCategory = when (kind) {
            ForeignTransactionKind.EXPENSE -> ObligationCategory.PERSONAL_DEBT
            ForeignTransactionKind.DEBT_LIABILITY -> ObligationCategory.PERSONAL_DEBT
            ForeignTransactionKind.INCOME_RECEIVABLE -> ObligationCategory.PERSONAL_RECEIVABLE
        }
        val isPaidNow = kind == ForeignTransactionKind.EXPENSE
        val obligation = ObligationEntity(
            counterpartyId = fxCpId,
            title = conversion.cleanTitle,
            category = obligationCategory.name,
            scheduleMode = ScheduleMode.RUNNING_LEDGER.name,
            principalAmountToman = conversion.convertedAmountToman,
            profitOrFeeToman = 0L,
            downPaymentToman = 0L,
            installmentCount = 1,
            paymentInterval = PaymentInterval.MONTHLY.name,
            firstDueDateJalali = normalizedDate,
            trustPriority = TrustPriority.NORMAL.name,
            notes = conversion.auditNoteFa,
            createdAtJalali = normalizedDate
        )
        val installment = InstallmentEntity(
            obligationId = 0L,
            installmentNumber = 1,
            title = "${conversion.cleanTitle} (${conversion.formattedForeignAmountFa})",
            dueDateJalali = normalizedDate,
            amountToman = conversion.convertedAmountToman,
            paidAmountToman = if (isPaidNow) conversion.convertedAmountToman else 0L,
            status = if (isPaidNow) InstallmentStatus.PAID.name else InstallmentStatus.PENDING.name,
            paidDateJalali = if (isPaidNow) normalizedDate else "",
            note = conversion.auditNoteFa
        )
        val linkedObligationId = createObligationWithSchedule(
            obligation = obligation,
            installments = listOf(installment)
        )

        // 3. Save structured Foreign Currency Transaction Record for FX log & revaluation tracking
        val currentList = _foreignTransactionsState.value
        val nextId = (currentList.maxOfOrNull { it.id } ?: 0L) + 1L
        val record = RecordedForeignTransactionRecord(
            id = nextId,
            titleFa = conversion.cleanTitle,
            currency = currency,
            foreignAmount = conversion.foreignAmount,
            manualRateToman = conversion.manualRateToman,
            convertedAmountToman = conversion.convertedAmountToman,
            kind = kind,
            budgetCategoryIconKey = budgetCategoryIconKey,
            dateJalali = normalizedDate,
            note = note.trim(),
            linkedObligationId = linkedObligationId
        )
        val updatedList = listOf(record) + currentList
        _foreignTransactionsState.value = updatedList
        prefs.edit()
            .putString(
                "recorded_foreign_transactions_v1",
                ForeignCurrencyTransactionEngine.serializeTransactions(updatedList)
            )
            .apply()

        TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext)
        TarazinoQuickAddExpenseButtonWidgetProvider.requestRefreshAll(appContext)
        return record
    }

    suspend fun deleteRecordedForeignTransaction(recordId: Long) {
        val currentList = _foreignTransactionsState.value
        val target = currentList.firstOrNull { it.id == recordId }
        val updatedList = currentList.filterNot { it.id == recordId }
        _foreignTransactionsState.value = updatedList
        prefs.edit()
            .putString(
                "recorded_foreign_transactions_v1",
                ForeignCurrencyTransactionEngine.serializeTransactions(updatedList)
            )
            .apply()
        target?.linkedObligationId?.let { obId ->
            deleteObligation(obId)
        }
        TarazinoQuickAddExpenseButtonWidgetProvider.requestRefreshAll(appContext)
    }

    // Custom Savings Goals CRUD
    suspend fun saveSavingsGoal(goal: SavingsGoalEntity): Long {
        val sanitized = goal.copy(
            title = goal.title.trim(),
            targetAmountToman = goal.targetAmountToman.coerceAtLeast(1L),
            savedAmountToman = goal.savedAmountToman.coerceAtLeast(0L),
            monthlyContributionTargetToman = goal.monthlyContributionTargetToman.coerceAtLeast(0L),
            createdAtJalali = goal.createdAtJalali.ifBlank { JalaliCalendarEngine.todayJalali() }
        )
        return if (sanitized.id == 0L) {
            dao.insertSavingsGoal(sanitized)
        } else {
            dao.updateSavingsGoal(sanitized)
            sanitized.id
        }
    }

    suspend fun addContributionToSavingsGoal(goalId: Long, deltaToman: Long) {
        dao.addContributionToSavingsGoal(goalId, deltaToman)
    }

    suspend fun setSavingsGoalSavedAmount(goalId: Long, savedAmountToman: Long) {
        dao.setSavingsGoalSavedAmount(goalId, savedAmountToman.coerceAtLeast(0L))
    }

    suspend fun deleteSavingsGoalById(goalId: Long) {
        dao.deleteSavingsGoalById(goalId)
    }

    // Debt Payoff Goals CRUD (Target Payoff Dates for Specific Debts)
    suspend fun upsertDebtPayoffGoal(
        obligationId: Long,
        targetPayoffDateJalali: String,
        monthlyCommitmentToman: Long = 0L,
        note: String = ""
    ): Long {
        val today = JalaliCalendarEngine.todayJalali()
        val normalizedTarget = JalaliCalendarEngine.normalizeJalaliDate(targetPayoffDateJalali)
        val existing = dao.getDebtPayoffGoalByObligationId(obligationId)
        val entity = DebtPayoffGoalEntity(
            id = existing?.id ?: 0L,
            obligationId = obligationId,
            targetPayoffDateJalali = normalizedTarget,
            monthlyCommitmentToman = monthlyCommitmentToman.coerceAtLeast(0L),
            note = note.trim(),
            createdAtJalali = existing?.createdAtJalali?.ifBlank { today } ?: today,
            updatedAtJalali = today
        )
        return dao.upsertDebtPayoffGoal(entity)
    }

    suspend fun deleteDebtPayoffGoalById(goalId: Long) {
        dao.deleteDebtPayoffGoalById(goalId)
    }

    suspend fun deleteDebtPayoffGoalByObligationId(obligationId: Long) {
        dao.deleteDebtPayoffGoalByObligationId(obligationId)
    }

    // Historical Net Worth Snapshots CRUD (Assets vs. Liabilities Over Time)
    suspend fun upsertNetWorthSnapshot(
        yearMonthJalali: String,
        cashAndBankToman: Long,
        investmentsAndGoldToman: Long,
        propertyAndOtherAssetsToman: Long,
        extraLiabilitiesToman: Long = 0L,
        note: String = ""
    ): Long {
        val today = JalaliCalendarEngine.todayJalali()
        val parsedYm = JalaliCalendarEngine.parseJalali("${yearMonthJalali.trim().take(7)}/01")
        val canonicalYm = JalaliCalendarEngine.formatMonthPrefix(parsedYm.year, parsedYm.month)
        val existing = dao.getNetWorthSnapshotByYearMonth(canonicalYm)
        val entity = NetWorthSnapshotEntity(
            id = existing?.id ?: 0L,
            yearMonthJalali = canonicalYm,
            cashAndBankToman = cashAndBankToman.coerceAtLeast(0L),
            investmentsAndGoldToman = investmentsAndGoldToman.coerceAtLeast(0L),
            propertyAndOtherAssetsToman = propertyAndOtherAssetsToman.coerceAtLeast(0L),
            extraLiabilitiesToman = extraLiabilitiesToman.coerceAtLeast(0L),
            note = note.trim(),
            recordedAtJalali = today
        )
        return dao.upsertNetWorthSnapshot(entity)
    }

    suspend fun deleteNetWorthSnapshotById(snapshotId: Long) {
        dao.deleteNetWorthSnapshotById(snapshotId)
    }

    // Custom Loan & Installment Categories and Color Labels CRUD
    suspend fun saveLoanCategory(
        draftId: Long = 0L,
        name: String,
        colorHex: Long,
        iconKey: LoanCategoryIconKey,
        baseObligationCategory: ObligationCategory = ObligationCategory.INSTALLMENT_LOAN
    ): com.example.domain.LoanCategoryValidationResult {
        val currentEffective = com.example.domain.LoanCustomCategoryEngine.resolveEffectiveCategories(
            dao.getAllLoanCategoriesOnce()
        )
        val validation = com.example.domain.LoanCustomCategoryEngine.validateCategoryDraft(
            draftId = draftId,
            rawName = name,
            colorHex = colorHex,
            iconKey = iconKey,
            baseObligationCategory = baseObligationCategory,
            existingCategories = currentEffective
        )
        return when (validation) {
            is com.example.domain.LoanCategoryValidationResult.Invalid -> validation
            is com.example.domain.LoanCategoryValidationResult.Valid -> {
                val insertedId = dao.upsertLoanCategory(validation.sanitized)
                val finalId = if (validation.sanitized.id != 0L) validation.sanitized.id else insertedId
                com.example.domain.LoanCategoryValidationResult.Valid(
                    validation.sanitized.copy(id = finalId)
                )
            }
        }
    }

    suspend fun deleteOrResetLoanCategory(categoryId: Long) {
        if (categoryId > 0L) {
            dao.clearCustomCategoryFromObligations(categoryId)
            dao.deleteLoanCategoryById(categoryId)
        } else {
            // Reset customized built-in starter category back to its default name/color/icon
            dao.deleteLoanCategoryById(categoryId)
        }
    }

    suspend fun assignLoanCategoryToObligation(obligationId: Long, categoryId: Long?) {
        dao.updateObligationCustomCategory(obligationId, categoryId)
    }

    // Recurring Monthly Bills CRUD (Rent, Subscriptions, Fixed Utilities)
    suspend fun saveRecurringBill(bill: RecurringBillEntity): Long {
        val sanitized = bill.copy(
            title = bill.title.trim(),
            amountToman = bill.amountToman.coerceAtLeast(1L),
            dueDayOfMonth = bill.dueDayOfMonth.coerceIn(1, 31),
            createdAtJalali = bill.createdAtJalali.ifBlank { JalaliCalendarEngine.todayJalali() }
        )
        return if (sanitized.id == 0L) {
            dao.insertRecurringBill(sanitized)
        } else {
            dao.updateRecurringBill(sanitized)
            sanitized.id
        }
    }

    suspend fun insertRecurringBillsBatch(bills: List<RecurringBillEntity>) {
        if (bills.isNotEmpty()) {
            dao.insertRecurringBills(bills)
        }
    }

    suspend fun setRecurringBillActive(billId: Long, active: Boolean) {
        dao.setRecurringBillActive(billId, active)
    }

    suspend fun setRecurringBillAutoDeduct(billId: Long, autoDeduct: Boolean) {
        dao.setRecurringBillAutoDeduct(billId, autoDeduct)
    }

    suspend fun setRecurringBillPaidForMonth(billId: Long, yearMonthJalali: String) {
        dao.setRecurringBillPaidForMonth(billId, yearMonthJalali)
    }

    suspend fun deleteRecurringBillById(billId: Long) {
        dao.deleteRecurringBillById(billId)
    }

    suspend fun addSubRecordAndSyncLedger(
        obligation: ObligationEntity,
        subRecord: LedgerSubRecordEntity
    ) {
        dao.insertSubRecord(subRecord)
        // Recalculate obligation principal or paid amounts if in RUNNING_LEDGER mode
        if (obligation.scheduleModeEnum == ScheduleMode.RUNNING_LEDGER) {
            val allSubs = dao.getAllSubRecordsOnce().filter { it.obligationId == obligation.id }
            val totalCharges = allSubs
                .filter { it.recordTypeEnum == SubRecordType.CHARGE }
                .sumOf { it.amountToman }
            val totalPayments = allSubs
                .filter { it.recordTypeEnum == SubRecordType.PAYMENT }
                .sumOf { it.amountToman }

            if (totalCharges > 0L) {
                dao.updateObligation(obligation.copy(principalAmountToman = totalCharges))
            }
            // Add or update ledger installment record to reflect net balance
            val existingInst = dao.getInstallmentsForObligation(obligation.id)
            if (subRecord.recordTypeEnum == SubRecordType.CHARGE) {
                val nextNum = (existingInst.maxOfOrNull { it.installmentNumber } ?: 0) + 1
                dao.insertInstallment(
                    InstallmentEntity(
                        obligationId = obligation.id,
                        installmentNumber = nextNum,
                        title = subRecord.title,
                        dueDateJalali = subRecord.dateJalali,
                        amountToman = subRecord.amountToman,
                        paidAmountToman = 0L,
                        status = InstallmentStatus.PENDING.name,
                        trackingCode = subRecord.receiptCode,
                        note = subRecord.note
                    )
                )
            } else {
                // Apply payment across unpaid installments oldest-first
                var paymentLeft = subRecord.amountToman
                for (inst in existingInst.sortedBy { it.dueDateJalali }) {
                    if (paymentLeft <= 0L) break
                    val rem = inst.remainingToman
                    if (rem > 0L) {
                        val applied = minOf(rem, paymentLeft)
                        val newPaid = inst.paidAmountToman + applied
                        val newStatus = if (newPaid >= inst.effectiveTotalToman) {
                            InstallmentStatus.PAID.name
                        } else {
                            InstallmentStatus.PARTIAL.name
                        }
                        dao.updateInstallment(
                            inst.copy(
                                paidAmountToman = newPaid,
                                status = newStatus,
                                paidDateJalali = subRecord.dateJalali,
                                trackingCode = subRecord.receiptCode.ifBlank { inst.trackingCode }
                            )
                        )
                        paymentLeft -= applied
                    }
                }
                // Keep totalPayments referenced for audit
                if (totalPayments >= totalCharges && totalCharges > 0L) {
                    dao.getInstallmentsForObligation(obligation.id).forEach { inst ->
                        if (inst.statusEnum != InstallmentStatus.PAID) {
                            dao.updateInstallment(
                                inst.copy(
                                    paidAmountToman = inst.effectiveTotalToman,
                                    status = InstallmentStatus.PAID.name,
                                    paidDateJalali = subRecord.dateJalali
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Serializes the entire offline Room database (all 8 tables) + non-secret financial preferences
     * into a structured JSON v2.0.0 backup string. Security credentials/PIN hashes are never exported.
     */
    suspend fun exportFullBackupJson(): String {
        val (json, _) = exportFullBackupJsonWithCounts()
        return json
    }

    suspend fun exportFullBackupJsonWithCounts(): Pair<String, BackupRestoreRecordCounts> {
        val counterparties = dao.getAllCounterpartiesOnce()
        val obligations = dao.getAllObligationsOnce()
        val installments = dao.getAllInstallmentsOnce()
        val subRecords = dao.getAllSubRecordsOnce()
        val events = dao.getAllEventsOnce()
        val budgetCategories = dao.getAllBudgetCategoriesOnce()
        val savingsGoals = dao.getAllSavingsGoalsOnce()
        val recurringBills = dao.getAllRecurringBillsOnce()
        val currentPrefs = _preferencesState.value

        val root = JSONObject()
        root.put("app", "Tarazino")
        root.put("version", "2.0.0")
        root.put("schemaVersion", 5)
        root.put("exportedAtJalali", JalaliCalendarEngine.todayJalali())
        root.put("monthlyIncomeToman", currentPrefs.monthlyIncomeToman)
        root.put("livingExpensePercent", currentPrefs.livingExpensePercent)
        root.put("monthlySavingsGoalTitle", currentPrefs.monthlySavingsGoalTitle)
        root.put("monthlySavingsTargetToman", currentPrefs.monthlySavingsTargetToman)
        root.put("monthlySavingsSavedToman", currentPrefs.monthlySavingsSavedToman)
        root.put("currencyUnit", currentPrefs.currencyUnit.name)

        val cpArr = JSONArray()
        counterparties.forEach { cp ->
            cpArr.put(
                JSONObject().apply {
                    put("id", cp.id)
                    put("name", cp.name)
                    put("category", cp.category)
                    put("avatarColorHex", cp.avatarColorHex)
                    put("cardNumber", cp.cardNumber)
                    put("shebaNumber", cp.shebaNumber)
                    put("phoneNumber", cp.phoneNumber)
                    put("trustPriority", cp.trustPriority)
                    put("description", cp.description)
                    put("createdAtJalali", cp.createdAtJalali)
                }
            )
        }
        root.put("counterparties", cpArr)

        val obArr = JSONArray()
        obligations.forEach { ob ->
            obArr.put(
                JSONObject().apply {
                    put("id", ob.id)
                    put("counterpartyId", ob.counterpartyId)
                    put("title", ob.title)
                    put("category", ob.category)
                    put("scheduleMode", ob.scheduleMode)
                    put("principalAmountToman", ob.principalAmountToman)
                    put("profitOrFeeToman", ob.profitOrFeeToman)
                    put("downPaymentToman", ob.downPaymentToman)
                    put("installmentCount", ob.installmentCount)
                    put("paymentInterval", ob.paymentInterval)
                    put("firstDueDateJalali", ob.firstDueDateJalali)
                    put("trustPriority", ob.trustPriority)
                    put("trackingOrCheckCode", ob.trackingOrCheckCode)
                    put("notes", ob.notes)
                    put("createdAtJalali", ob.createdAtJalali)
                }
            )
        }
        root.put("obligations", obArr)

        val instArr = JSONArray()
        installments.forEach { inst ->
            instArr.put(
                JSONObject().apply {
                    put("id", inst.id)
                    put("obligationId", inst.obligationId)
                    put("installmentNumber", inst.installmentNumber)
                    put("title", inst.title)
                    put("dueDateJalali", inst.dueDateJalali)
                    put("amountToman", inst.amountToman)
                    put("paidAmountToman", inst.paidAmountToman)
                    put("lateFeeToman", inst.lateFeeToman)
                    put("discountToman", inst.discountToman)
                    put("status", inst.status)
                    put("paidDateJalali", inst.paidDateJalali)
                    put("trackingCode", inst.trackingCode)
                    put("snoozedUntilJalali", inst.snoozedUntilJalali)
                    put("note", inst.note)
                }
            )
        }
        root.put("installments", instArr)

        val subArr = JSONArray()
        subRecords.forEach { sr ->
            subArr.put(
                JSONObject().apply {
                    put("id", sr.id)
                    put("obligationId", sr.obligationId)
                    put("title", sr.title)
                    put("dateJalali", sr.dateJalali)
                    put("amountToman", sr.amountToman)
                    put("recordType", sr.recordType)
                    put("receiptCode", sr.receiptCode)
                    put("note", sr.note)
                }
            )
        }
        root.put("subRecords", subArr)

        val eventsArr = JSONArray()
        events.forEach { ev ->
            eventsArr.put(
                JSONObject().apply {
                    put("id", ev.id)
                    put("title", ev.title)
                    put("eventType", ev.eventType)
                    put("dateJalali", ev.dateJalali)
                    put("amountToman", ev.amountToman)
                    put("isCompleted", ev.isCompleted)
                    if (ev.obligationId != null) put("obligationId", ev.obligationId) else put("obligationId", JSONObject.NULL)
                    if (ev.installmentId != null) put("installmentId", ev.installmentId) else put("installmentId", JSONObject.NULL)
                    put("counterpartyName", ev.counterpartyName)
                    put("notes", ev.notes)
                    put("createdAtJalali", ev.createdAtJalali)
                }
            )
        }
        root.put("events", eventsArr)

        val budgetArr = JSONArray()
        budgetCategories.forEach { bc ->
            budgetArr.put(
                JSONObject().apply {
                    put("id", bc.id)
                    put("name", bc.name)
                    put("iconKey", bc.iconKey)
                    put("colorHex", bc.colorHex)
                    put("yearMonthJalali", bc.yearMonthJalali)
                    put("monthlyLimitToman", bc.monthlyLimitToman)
                    put("actualSpentToman", bc.actualSpentToman)
                    put("notes", bc.notes)
                    put("createdAtJalali", bc.createdAtJalali)
                }
            )
        }
        root.put("budgetCategories", budgetArr)

        val goalsArr = JSONArray()
        savingsGoals.forEach { sg ->
            goalsArr.put(
                JSONObject().apply {
                    put("id", sg.id)
                    put("title", sg.title)
                    put("category", sg.category)
                    put("colorHex", sg.colorHex)
                    put("targetAmountToman", sg.targetAmountToman)
                    put("savedAmountToman", sg.savedAmountToman)
                    put("monthlyContributionTargetToman", sg.monthlyContributionTargetToman)
                    put("targetDateJalali", sg.targetDateJalali)
                    if (sg.linkedBudgetCategoryId != null) {
                        put("linkedBudgetCategoryId", sg.linkedBudgetCategoryId)
                    } else {
                        put("linkedBudgetCategoryId", JSONObject.NULL)
                    }
                    put("notes", sg.notes)
                    put("createdAtJalali", sg.createdAtJalali)
                }
            )
        }
        root.put("savingsGoals", goalsArr)

        val billsArr = JSONArray()
        recurringBills.forEach { bill ->
            billsArr.put(
                JSONObject().apply {
                    put("id", bill.id)
                    put("title", bill.title)
                    put("category", bill.category)
                    put("amountToman", bill.amountToman)
                    put("billingCycle", bill.billingCycle)
                    put("dueDayOfMonth", bill.dueDayOfMonth)
                    put("isActive", bill.isActive)
                    put("autoDeductFromBudget", bill.autoDeductFromBudget)
                    put("lastPaidYearMonthJalali", bill.lastPaidYearMonthJalali)
                    put("notes", bill.notes)
                    put("createdAtJalali", bill.createdAtJalali)
                }
            )
        }
        root.put("recurringBills", billsArr)

        val counts = BackupRestoreRecordCounts(
            counterparties = counterparties.size,
            obligations = obligations.size,
            installments = installments.size,
            subRecords = subRecords.size,
            events = events.size,
            budgetCategories = budgetCategories.size,
            savingsGoals = savingsGoals.size,
            recurringBills = recurringBills.size
        )
        return root.toString(2) to counts
    }

    /**
     * Restores the entire offline Room database (all 8 tables) from a JSON backup string.
     * Parses and validates every record BEFORE touching Room, then executes inside a single
     * atomic Room transaction when available. Backward-compatible with v1.0.0 backups.
     */
    suspend fun importFullBackupJson(jsonStr: String): Boolean {
        return importFullBackupJsonDetailed(jsonStr) != null
    }

    suspend fun importFullBackupJsonDetailed(jsonStr: String): BackupRestoreRecordCounts? {
        return try {
            val root = JSONObject(jsonStr)
            val appName = root.optString("app", "")
            val cpArr = root.optJSONArray("counterparties") ?: return null
            if (appName.isNotBlank() && appName != "Tarazino") return null

            val obArr = root.optJSONArray("obligations") ?: JSONArray()
            val instArr = root.optJSONArray("installments") ?: JSONArray()
            val subArr = root.optJSONArray("subRecords") ?: JSONArray()
            val eventsArr = root.optJSONArray("events") ?: JSONArray()
            val budgetArr = root.optJSONArray("budgetCategories") ?: JSONArray()
            val goalsArr = root.optJSONArray("savingsGoals") ?: JSONArray()
            val billsArr = root.optJSONArray("recurringBills") ?: JSONArray()

            // Stage 1: Parse and sanitize all 8 tables completely in memory before modifying Room
            val parsedCounterparties = buildList {
                for (i in 0 until cpArr.length()) {
                    val obj = cpArr.getJSONObject(i)
                    add(
                        CounterpartyEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            name = obj.optString("name", "طرف‌حساب").take(140),
                            category = obj.optString("category", EntityCategory.BANK.name),
                            avatarColorHex = obj.optLong("avatarColorHex", 0xFF35B8AB),
                            cardNumber = obj.optString("cardNumber", "").take(32),
                            shebaNumber = obj.optString("shebaNumber", "").take(40),
                            phoneNumber = obj.optString("phoneNumber", "").take(24),
                            trustPriority = obj.optString("trustPriority", TrustPriority.NORMAL.name),
                            description = obj.optString("description", "").take(500),
                            createdAtJalali = obj.optString("createdAtJalali", "1405/08/01").take(16)
                        )
                    )
                }
            }

            val parsedObligations = buildList {
                for (i in 0 until obArr.length()) {
                    val obj = obArr.getJSONObject(i)
                    add(
                        ObligationEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            counterpartyId = obj.optLong("counterpartyId", 1L).coerceAtLeast(0L),
                            title = obj.optString("title", "تعهد مالی").take(160),
                            category = obj.optString("category", ObligationCategory.INSTALLMENT_LOAN.name),
                            scheduleMode = obj.optString("scheduleMode", ScheduleMode.AUTO_SCHEDULE.name),
                            principalAmountToman = obj.optLong("principalAmountToman", 0L).coerceAtLeast(0L),
                            profitOrFeeToman = obj.optLong("profitOrFeeToman", 0L).coerceAtLeast(0L),
                            downPaymentToman = obj.optLong("downPaymentToman", 0L).coerceAtLeast(0L),
                            installmentCount = obj.optInt("installmentCount", 1).coerceIn(1, 600),
                            paymentInterval = obj.optString("paymentInterval", PaymentInterval.MONTHLY.name),
                            firstDueDateJalali = obj.optString("firstDueDateJalali", "1405/08/01").take(16),
                            trustPriority = obj.optString("trustPriority", TrustPriority.NORMAL.name),
                            trackingOrCheckCode = obj.optString("trackingOrCheckCode", "").take(64),
                            notes = obj.optString("notes", "").take(1000),
                            createdAtJalali = obj.optString("createdAtJalali", "1405/08/01").take(16)
                        )
                    )
                }
            }

            val parsedInstallments = buildList {
                for (i in 0 until instArr.length()) {
                    val obj = instArr.getJSONObject(i)
                    add(
                        InstallmentEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            obligationId = obj.optLong("obligationId", 1L).coerceAtLeast(0L),
                            installmentNumber = obj.optInt("installmentNumber", i + 1).coerceAtLeast(1),
                            title = obj.optString("title", "قسط").take(160),
                            dueDateJalali = obj.optString("dueDateJalali", "1405/08/01").take(16),
                            amountToman = obj.optLong("amountToman", 0L).coerceAtLeast(0L),
                            paidAmountToman = obj.optLong("paidAmountToman", 0L).coerceAtLeast(0L),
                            lateFeeToman = obj.optLong("lateFeeToman", 0L).coerceAtLeast(0L),
                            discountToman = obj.optLong("discountToman", 0L).coerceAtLeast(0L),
                            status = obj.optString("status", InstallmentStatus.PENDING.name),
                            paidDateJalali = obj.optString("paidDateJalali", "").take(16),
                            trackingCode = obj.optString("trackingCode", "").take(64),
                            snoozedUntilJalali = obj.optString("snoozedUntilJalali", "").take(16),
                            note = obj.optString("note", "").take(1000)
                        )
                    )
                }
            }

            val parsedSubRecords = buildList {
                for (i in 0 until subArr.length()) {
                    val obj = subArr.getJSONObject(i)
                    add(
                        LedgerSubRecordEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            obligationId = obj.optLong("obligationId", 1L).coerceAtLeast(0L),
                            title = obj.optString("title", "تراکنش").take(160),
                            dateJalali = obj.optString("dateJalali", "1405/08/01").take(16),
                            amountToman = obj.optLong("amountToman", 0L).coerceAtLeast(0L),
                            recordType = obj.optString("recordType", SubRecordType.CHARGE.name),
                            receiptCode = obj.optString("receiptCode", "").take(64),
                            note = obj.optString("note", "").take(1000)
                        )
                    )
                }
            }

            val parsedEvents = buildList {
                for (i in 0 until eventsArr.length()) {
                    val obj = eventsArr.getJSONObject(i)
                    add(
                        EventEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            title = obj.optString("title", "رویداد مالی").take(160),
                            eventType = obj.optString("eventType", EventType.LOAN_DUE_DATE.name),
                            dateJalali = obj.optString("dateJalali", "1405/08/01").take(16),
                            amountToman = obj.optLong("amountToman", 0L).coerceAtLeast(0L),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            obligationId = if (obj.isNull("obligationId")) null else obj.optLong("obligationId", 0L).takeIf { it > 0L },
                            installmentId = if (obj.isNull("installmentId")) null else obj.optLong("installmentId", 0L).takeIf { it > 0L },
                            counterpartyName = obj.optString("counterpartyName", "").take(140),
                            notes = obj.optString("notes", "").take(1000),
                            createdAtJalali = obj.optString("createdAtJalali", "").take(16)
                        )
                    )
                }
            }

            val parsedBudgets = buildList {
                for (i in 0 until budgetArr.length()) {
                    val obj = budgetArr.getJSONObject(i)
                    add(
                        BudgetCategoryEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            name = obj.optString("name", "دسته بودجه").take(120),
                            iconKey = obj.optString("iconKey", BudgetCategoryIconKey.OTHER.name),
                            colorHex = obj.optLong("colorHex", BudgetCategoryIconKey.OTHER.colorHex),
                            yearMonthJalali = obj.optString("yearMonthJalali", "1405/08").take(10),
                            monthlyLimitToman = obj.optLong("monthlyLimitToman", 0L).coerceAtLeast(0L),
                            actualSpentToman = obj.optLong("actualSpentToman", 0L).coerceAtLeast(0L),
                            notes = obj.optString("notes", "").take(500),
                            createdAtJalali = obj.optString("createdAtJalali", "").take(16)
                        )
                    )
                }
            }

            val parsedGoals = buildList {
                for (i in 0 until goalsArr.length()) {
                    val obj = goalsArr.getJSONObject(i)
                    add(
                        SavingsGoalEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            title = obj.optString("title", "هدف پس‌انداز").take(140),
                            category = obj.optString("category", SavingsGoalCategory.CUSTOM.name),
                            colorHex = obj.optLong("colorHex", SavingsGoalCategory.CUSTOM.colorHex),
                            targetAmountToman = obj.optLong("targetAmountToman", 0L).coerceAtLeast(0L),
                            savedAmountToman = obj.optLong("savedAmountToman", 0L).coerceAtLeast(0L),
                            monthlyContributionTargetToman = obj.optLong("monthlyContributionTargetToman", 0L).coerceAtLeast(0L),
                            targetDateJalali = obj.optString("targetDateJalali", "").take(16),
                            linkedBudgetCategoryId = if (obj.isNull("linkedBudgetCategoryId")) null else obj.optLong("linkedBudgetCategoryId", 0L).takeIf { it > 0L },
                            notes = obj.optString("notes", "").take(500),
                            createdAtJalali = obj.optString("createdAtJalali", "").take(16)
                        )
                    )
                }
            }

            val parsedBills = buildList {
                for (i in 0 until billsArr.length()) {
                    val obj = billsArr.getJSONObject(i)
                    add(
                        RecurringBillEntity(
                            id = obj.optLong("id", 0L).coerceAtLeast(0L),
                            title = obj.optString("title", "قبض ثابت").take(140),
                            category = obj.optString("category", RecurringBillCategory.OTHER_BILL.name),
                            amountToman = obj.optLong("amountToman", 0L).coerceAtLeast(0L),
                            billingCycle = obj.optString("billingCycle", RecurringBillingCycle.MONTHLY.name),
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", 1).coerceIn(1, 31),
                            isActive = obj.optBoolean("isActive", true),
                            autoDeductFromBudget = obj.optBoolean("autoDeductFromBudget", true),
                            lastPaidYearMonthJalali = obj.optString("lastPaidYearMonthJalali", "").take(10),
                            notes = obj.optString("notes", "").take(500),
                            createdAtJalali = obj.optString("createdAtJalali", "").take(16)
                        )
                    )
                }
            }

            // Stage 2: Atomic Room transaction restore (all-or-nothing rollback on failure)
            val applyRoomRestore: suspend () -> Unit = {
                dao.clearAllRecurringBills()
                dao.clearAllSavingsGoals()
                dao.clearAllBudgetCategories()
                dao.clearAllEvents()
                dao.clearAllInstallments()
                dao.clearAllSubRecords()
                dao.clearAllObligations()
                dao.clearAllCounterparties()

                parsedCounterparties.forEach { dao.insertCounterparty(it) }
                parsedObligations.forEach { dao.insertObligation(it) }
                if (parsedInstallments.isNotEmpty()) dao.insertInstallments(parsedInstallments)
                if (parsedSubRecords.isNotEmpty()) dao.insertSubRecords(parsedSubRecords)
                if (parsedEvents.isNotEmpty()) dao.insertEvents(parsedEvents)
                if (parsedBudgets.isNotEmpty()) dao.insertBudgetCategories(parsedBudgets)
                if (parsedGoals.isNotEmpty()) dao.insertSavingsGoals(parsedGoals)
                if (parsedBills.isNotEmpty()) dao.insertRecurringBills(parsedBills)
            }

            if (database != null) {
                database.withTransaction { applyRoomRestore() }
            } else {
                applyRoomRestore()
            }

            // Stage 3: Restore non-secret financial preferences
            val income = root.optLong("monthlyIncomeToman", -1L)
            val livingPct = root.optInt("livingExpensePercent", -1)
            val savingsTitle = root.optString("monthlySavingsGoalTitle", "")
            val savingsTarget = root.optLong("monthlySavingsTargetToman", -1L)
            val savingsSaved = root.optLong("monthlySavingsSavedToman", -1L)
            val unitName = root.optString("currencyUnit", "")
            val parsedUnit = runCatching { CurrencyUnit.valueOf(unitName) }.getOrNull()

            updatePreferences { prev ->
                prev.copy(
                    monthlyIncomeToman = if (income >= 0L) income else prev.monthlyIncomeToman,
                    livingExpensePercent = if (livingPct in 0..100) livingPct else prev.livingExpensePercent,
                    monthlySavingsGoalTitle = savingsTitle.ifBlank { prev.monthlySavingsGoalTitle },
                    monthlySavingsTargetToman = if (savingsTarget >= 0L) savingsTarget else prev.monthlySavingsTargetToman,
                    monthlySavingsSavedToman = if (savingsSaved >= 0L) savingsSaved else prev.monthlySavingsSavedToman,
                    currencyUnit = parsedUnit ?: prev.currencyUnit
                )
            }

            runCatching { TarazinoQuickLogWidgetProvider.requestRefreshAll(appContext) }
            runCatching { TarazinoQuickAddExpenseButtonWidgetProvider.requestRefreshAll(appContext) }

            BackupRestoreRecordCounts(
                counterparties = parsedCounterparties.size,
                obligations = parsedObligations.size,
                installments = parsedInstallments.size,
                subRecords = parsedSubRecords.size,
                events = parsedEvents.size,
                budgetCategories = parsedBudgets.size,
                savingsGoals = parsedGoals.size,
                recurringBills = parsedBills.size
            )
        } catch (_: Exception) {
            null
        }
    }

    // =========================================================================
    // ENCRYPTED LOCAL FOLDER BACKUP & RESTORE (AES-256-GCM + SAF / PRIVATE VAULT)
    // =========================================================================

    fun getSavedLocalBackupFolderTreeUri(): String? {
        return prefs.getString("local_encrypted_backup_tree_uri", null)?.takeIf { it.isNotBlank() }
    }

    fun getSavedLocalBackupFolderDisplayName(): String {
        val treeUri = getSavedLocalBackupFolderTreeUri()
        val stored = prefs.getString("local_encrypted_backup_folder_name", null)
        return if (!treeUri.isNullOrBlank() && !stored.isNullOrBlank()) {
            stored
        } else {
            encryptedBackupStorage.resolveFolderDisplayName(treeUri)
        }
    }

    fun getLastEncryptedBackupJalali(): String {
        return prefs.getString("local_encrypted_backup_last_jalali", "") ?: ""
    }

    fun getLastEncryptedBackupFileName(): String {
        return prefs.getString("local_encrypted_backup_last_file", "") ?: ""
    }

    fun saveLocalBackupFolderTreeUri(treeUriString: String?, customDisplayName: String? = null) {
        if (!treeUriString.isNullOrBlank()) {
            encryptedBackupStorage.persistTreePermissionIfPossible(Uri.parse(treeUriString))
        }
        val resolvedName = customDisplayName?.takeIf { it.isNotBlank() }
            ?: encryptedBackupStorage.resolveFolderDisplayName(treeUriString)
        prefs.edit()
            .putString("local_encrypted_backup_tree_uri", treeUriString ?: "")
            .putString("local_encrypted_backup_folder_name", resolvedName)
            .apply()
    }

    suspend fun listLocalEncryptedBackups(): List<LocalBackupFileEntry> = withContext(Dispatchers.IO) {
        encryptedBackupStorage.listBackups(getSavedLocalBackupFolderTreeUri())
    }

    suspend fun exportEncryptedBackupToLocalFolder(
        passphrase: String
    ): Pair<LocalBackupFileEntry, BackupRestoreRecordCounts> = withContext(Dispatchers.IO) {
        val passChars = passphrase.toCharArray()
        try {
            val (jsonPayload, counts) = exportFullBackupJsonWithCounts()
            val encryptedBytes = EncryptedLocalBackupCrypto.encryptUtf8(
                plaintextUtf8 = jsonPayload,
                passphrase = passChars
            )
            val entry = encryptedBackupStorage.writeEncryptedBackup(
                encryptedBytes = encryptedBytes,
                treeUriString = getSavedLocalBackupFolderTreeUri()
            )
            val todayJalali = JalaliCalendarEngine.todayJalali()
            prefs.edit()
                .putString("local_encrypted_backup_last_jalali", todayJalali)
                .putString("local_encrypted_backup_last_file", entry.fileName)
                .apply()
            entry to counts
        } finally {
            passChars.fill('\u0000')
        }
    }

    suspend fun importEncryptedBackupFromLocalEntry(
        entry: LocalBackupFileEntry,
        passphrase: String
    ): BackupRestoreRecordCounts = withContext(Dispatchers.IO) {
        val passChars = passphrase.toCharArray()
        try {
            val encryptedBytes = encryptedBackupStorage.readBackupBytes(entry)
            val decryptedJson = EncryptedLocalBackupCrypto.decryptUtf8(encryptedBytes, passChars)
            importFullBackupJsonDetailed(decryptedJson)
                ?: throw EncryptedBackupException(
                    EncryptedBackupErrorReason.DATABASE_VALIDATION_ERROR,
                    "ساختار داده‌های داخل فایل پشتیبان معتبر نیست و هیچ تغییری در پایگاه داده اعمال نشد."
                )
        } finally {
            passChars.fill('\u0000')
        }
    }

    suspend fun importEncryptedBackupFromDocumentUri(
        documentUriString: String,
        passphrase: String
    ): BackupRestoreRecordCounts = withContext(Dispatchers.IO) {
        val passChars = passphrase.toCharArray()
        try {
            val encryptedBytes = encryptedBackupStorage.readBytesFromDocumentUri(Uri.parse(documentUriString))
            val decryptedJson = EncryptedLocalBackupCrypto.decryptUtf8(encryptedBytes, passChars)
            importFullBackupJsonDetailed(decryptedJson)
                ?: throw EncryptedBackupException(
                    EncryptedBackupErrorReason.DATABASE_VALIDATION_ERROR,
                    "ساختار داده‌های داخل فایل پشتیبان معتبر نیست و هیچ تغییری در پایگاه داده اعمال نشد."
                )
        } finally {
            passChars.fill('\u0000')
        }
    }

    suspend fun deleteLocalEncryptedBackup(entry: LocalBackupFileEntry): Boolean = withContext(Dispatchers.IO) {
        encryptedBackupStorage.deleteBackup(entry)
    }
}
