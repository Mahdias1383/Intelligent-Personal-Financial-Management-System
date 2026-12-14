package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TarazinoDao {

    // Counterparties
    @Query("SELECT * FROM counterparties ORDER BY id DESC")
    fun observeAllCounterparties(): Flow<List<CounterpartyEntity>>

    @Query("SELECT * FROM counterparties ORDER BY id DESC")
    suspend fun getAllCounterpartiesOnce(): List<CounterpartyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCounterparty(entity: CounterpartyEntity): Long

    @Update
    suspend fun updateCounterparty(entity: CounterpartyEntity)

    @Query("DELETE FROM counterparties WHERE id = :id")
    suspend fun deleteCounterpartyById(id: Long)

    // Obligations
    @Query("SELECT * FROM obligations ORDER BY firstDueDateJalali ASC, id DESC")
    fun observeAllObligations(): Flow<List<ObligationEntity>>

    @Query("SELECT * FROM obligations ORDER BY firstDueDateJalali ASC, id DESC")
    suspend fun getAllObligationsOnce(): List<ObligationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObligation(obligation: ObligationEntity): Long

    @Update
    suspend fun updateObligation(obligation: ObligationEntity)

    @Query(
        "UPDATE obligations SET ownershipScope = :ownershipScope, customTagLabel = :customTagLabel, customTagColorHex = :customTagColorHex WHERE id = :obligationId"
    )
    suspend fun updateObligationColorTag(
        obligationId: Long,
        ownershipScope: String,
        customTagLabel: String,
        customTagColorHex: Long
    )

    @Query("DELETE FROM obligations WHERE id = :id")
    suspend fun deleteObligationById(id: Long)

    @Query("DELETE FROM obligations WHERE counterpartyId = :counterpartyId")
    suspend fun deleteObligationsByCounterparty(counterpartyId: Long)

    // Installments
    @Query("SELECT * FROM installments ORDER BY dueDateJalali ASC, installmentNumber ASC")
    fun observeAllInstallments(): Flow<List<InstallmentEntity>>

    @Query("SELECT * FROM installments ORDER BY dueDateJalali ASC, installmentNumber ASC")
    suspend fun getAllInstallmentsOnce(): List<InstallmentEntity>

    @Query("SELECT * FROM installments WHERE obligationId = :obligationId ORDER BY installmentNumber ASC")
    suspend fun getInstallmentsForObligation(obligationId: Long): List<InstallmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallment(installment: InstallmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(installments: List<InstallmentEntity>)

    @Update
    suspend fun updateInstallment(installment: InstallmentEntity)

    @Query("DELETE FROM installments WHERE id = :id")
    suspend fun deleteInstallmentById(id: Long)

    @Query("DELETE FROM installments WHERE obligationId = :obligationId")
    suspend fun deleteInstallmentsByObligation(obligationId: Long)

    // Ledger Sub-Records
    @Query("SELECT * FROM ledger_sub_records ORDER BY dateJalali DESC, id DESC")
    fun observeAllSubRecords(): Flow<List<LedgerSubRecordEntity>>

    @Query("SELECT * FROM ledger_sub_records ORDER BY dateJalali DESC, id DESC")
    suspend fun getAllSubRecordsOnce(): List<LedgerSubRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubRecord(subRecord: LedgerSubRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubRecords(subRecords: List<LedgerSubRecordEntity>)

    @Query("DELETE FROM ledger_sub_records WHERE id = :id")
    suspend fun deleteSubRecordById(id: Long)

    @Query("DELETE FROM ledger_sub_records WHERE obligationId = :obligationId")
    suspend fun deleteSubRecordsByObligation(obligationId: Long)

    // Calendar Events (Loan Due Dates & Payment Milestones)
    @Query("SELECT * FROM events ORDER BY dateJalali ASC, id DESC")
    fun observeAllEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE dateJalali LIKE :monthPrefix || '%' ORDER BY dateJalali ASC, id DESC")
    fun observeEventsForMonth(monthPrefix: String): Flow<List<EventEntity>>

    @Query(
        """
        SELECT
            substr(dateJalali, 1, 7) AS yearMonth,
            COALESCE(SUM(amountToman), 0) AS totalAmountToman,
            COALESCE(SUM(CASE WHEN isCompleted = 1 THEN amountToman ELSE 0 END), 0) AS completedAmountToman,
            COALESCE(SUM(CASE WHEN isCompleted = 0 THEN amountToman ELSE 0 END), 0) AS pendingAmountToman,
            COALESCE(SUM(CASE WHEN eventType = 'PAYMENT_MILESTONE' THEN amountToman ELSE 0 END), 0) AS milestoneAmountToman,
            COALESCE(SUM(CASE WHEN eventType = 'LOAN_DUE_DATE' THEN amountToman ELSE 0 END), 0) AS loanDueAmountToman,
            COALESCE(SUM(CASE WHEN eventType = 'CHECK_MATURITY' THEN amountToman ELSE 0 END), 0) AS checkAmountToman,
            COUNT(*) AS totalEventCount,
            SUM(CASE WHEN eventType = 'PAYMENT_MILESTONE' THEN 1 ELSE 0 END) AS milestoneCount,
            SUM(CASE WHEN isCompleted = 1 THEN 1 ELSE 0 END) AS completedCount
        FROM events
        WHERE length(dateJalali) >= 7
        GROUP BY substr(dateJalali, 1, 7)
        ORDER BY yearMonth ASC
        """
    )
    fun observeMonthlyMilestoneExpenseTrends(): Flow<List<MonthlyMilestoneExpenseAggregate>>

    @Query("SELECT * FROM events ORDER BY dateJalali ASC, id DESC")
    suspend fun getAllEventsOnce(): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<EventEntity>)

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("UPDATE events SET isCompleted = :completed WHERE id = :id")
    suspend fun setEventCompleted(id: Long, completed: Boolean)

    @Query("UPDATE events SET isCompleted = :completed WHERE installmentId = :installmentId")
    suspend fun setEventCompletedByInstallmentId(installmentId: Long, completed: Boolean)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEventById(id: Long)

    @Query("DELETE FROM events WHERE obligationId = :obligationId")
    suspend fun deleteEventsByObligation(obligationId: Long)

    @Query("DELETE FROM events WHERE installmentId = :installmentId")
    suspend fun deleteEventsByInstallmentId(installmentId: Long)

    // Monthly Budget Categories & Actual Spending Tracker
    @Query("SELECT * FROM budget_categories ORDER BY yearMonthJalali DESC, id ASC")
    fun observeAllBudgetCategories(): Flow<List<BudgetCategoryEntity>>

    @Query("SELECT * FROM budget_categories ORDER BY yearMonthJalali DESC, id ASC")
    suspend fun getAllBudgetCategoriesOnce(): List<BudgetCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgetCategory(category: BudgetCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgetCategories(categories: List<BudgetCategoryEntity>)

    @Update
    suspend fun updateBudgetCategory(category: BudgetCategoryEntity)

    @Query("UPDATE budget_categories SET actualSpentToman = MAX(0, actualSpentToman + :deltaToman) WHERE id = :id")
    suspend fun addSpendingToBudgetCategory(id: Long, deltaToman: Long)

    @Query("UPDATE budget_categories SET actualSpentToman = MAX(0, :spentToman) WHERE id = :id")
    suspend fun setBudgetCategorySpent(id: Long, spentToman: Long)

    @Query("DELETE FROM budget_categories WHERE id = :id")
    suspend fun deleteBudgetCategoryById(id: Long)

    // Custom Savings Goals
    @Query("SELECT * FROM savings_goals ORDER BY id ASC")
    fun observeAllSavingsGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY id ASC")
    suspend fun getAllSavingsGoalsOnce(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoals(goals: List<SavingsGoalEntity>)

    @Update
    suspend fun updateSavingsGoal(goal: SavingsGoalEntity)

    @Query("UPDATE savings_goals SET savedAmountToman = MAX(0, savedAmountToman + :deltaToman) WHERE id = :id")
    suspend fun addContributionToSavingsGoal(id: Long, deltaToman: Long)

    @Query("UPDATE savings_goals SET savedAmountToman = MAX(0, :savedAmountToman) WHERE id = :id")
    suspend fun setSavingsGoalSavedAmount(id: Long, savedAmountToman: Long)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteSavingsGoalById(id: Long)

    // Recurring Monthly Bills (Rent, Subscriptions, Fixed Utilities)
    @Query("SELECT * FROM recurring_bills ORDER BY isActive DESC, dueDayOfMonth ASC, id ASC")
    fun observeAllRecurringBills(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills ORDER BY isActive DESC, dueDayOfMonth ASC, id ASC")
    suspend fun getAllRecurringBillsOnce(): List<RecurringBillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringBill(bill: RecurringBillEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringBills(bills: List<RecurringBillEntity>)

    @Update
    suspend fun updateRecurringBill(bill: RecurringBillEntity)

    @Query("UPDATE recurring_bills SET isActive = :active WHERE id = :id")
    suspend fun setRecurringBillActive(id: Long, active: Boolean)

    @Query("UPDATE recurring_bills SET autoDeductFromBudget = :autoDeduct WHERE id = :id")
    suspend fun setRecurringBillAutoDeduct(id: Long, autoDeduct: Boolean)

    @Query("UPDATE recurring_bills SET lastPaidYearMonthJalali = :yearMonthJalali WHERE id = :id")
    suspend fun setRecurringBillPaidForMonth(id: Long, yearMonthJalali: String)

    @Query("DELETE FROM recurring_bills WHERE id = :id")
    suspend fun deleteRecurringBillById(id: Long)

    // Debt Payoff Goals (Target Payoff Dates for Specific Debts)
    @Query("SELECT * FROM debt_payoff_goals ORDER BY targetPayoffDateJalali ASC, id ASC")
    fun observeAllDebtPayoffGoals(): Flow<List<DebtPayoffGoalEntity>>

    @Query("SELECT * FROM debt_payoff_goals ORDER BY targetPayoffDateJalali ASC, id ASC")
    suspend fun getAllDebtPayoffGoalsOnce(): List<DebtPayoffGoalEntity>

    @Query("SELECT * FROM debt_payoff_goals WHERE obligationId = :obligationId LIMIT 1")
    suspend fun getDebtPayoffGoalByObligationId(obligationId: Long): DebtPayoffGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebtPayoffGoal(goal: DebtPayoffGoalEntity): Long

    @Query("DELETE FROM debt_payoff_goals WHERE id = :id")
    suspend fun deleteDebtPayoffGoalById(id: Long)

    @Query("DELETE FROM debt_payoff_goals WHERE obligationId = :obligationId")
    suspend fun deleteDebtPayoffGoalByObligationId(obligationId: Long)

    // Historical Net Worth Snapshots (Assets vs. Liabilities Over Time)
    @Query("SELECT * FROM net_worth_snapshots ORDER BY yearMonthJalali ASC, id ASC")
    fun observeAllNetWorthSnapshots(): Flow<List<NetWorthSnapshotEntity>>

    @Query("SELECT * FROM net_worth_snapshots ORDER BY yearMonthJalali ASC, id ASC")
    suspend fun getAllNetWorthSnapshotsOnce(): List<NetWorthSnapshotEntity>

    @Query("SELECT * FROM net_worth_snapshots WHERE yearMonthJalali = :yearMonthJalali LIMIT 1")
    suspend fun getNetWorthSnapshotByYearMonth(yearMonthJalali: String): NetWorthSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNetWorthSnapshot(snapshot: NetWorthSnapshotEntity): Long

    @Query("DELETE FROM net_worth_snapshots WHERE id = :id")
    suspend fun deleteNetWorthSnapshotById(id: Long)

    // Custom Loan & Installment Categories and Color Labels
    @Query("SELECT * FROM loan_categories ORDER BY sortOrder ASC, id ASC")
    fun observeAllLoanCategories(): Flow<List<LoanCategoryEntity>>

    @Query("SELECT * FROM loan_categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllLoanCategoriesOnce(): List<LoanCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoanCategory(category: LoanCategoryEntity): Long

    @Query("DELETE FROM loan_categories WHERE id = :id")
    suspend fun deleteLoanCategoryById(id: Long)

    @Query("UPDATE obligations SET customCategoryId = :categoryId WHERE id = :obligationId")
    suspend fun updateObligationCustomCategory(obligationId: Long, categoryId: Long?)

    @Query("UPDATE obligations SET customCategoryId = NULL WHERE customCategoryId = :categoryId")
    suspend fun clearCustomCategoryFromObligations(categoryId: Long)

    // Full Reset
    @Query("DELETE FROM loan_categories")
    suspend fun clearAllLoanCategories()

    @Query("DELETE FROM net_worth_snapshots")
    suspend fun clearAllNetWorthSnapshots()

    @Query("DELETE FROM debt_payoff_goals")
    suspend fun clearAllDebtPayoffGoals()

    @Query("DELETE FROM recurring_bills")
    suspend fun clearAllRecurringBills()

    @Query("DELETE FROM savings_goals")
    suspend fun clearAllSavingsGoals()

    @Query("DELETE FROM budget_categories")
    suspend fun clearAllBudgetCategories()

    @Query("DELETE FROM events")
    suspend fun clearAllEvents()

    @Query("DELETE FROM installments")
    suspend fun clearAllInstallments()

    @Query("DELETE FROM ledger_sub_records")
    suspend fun clearAllSubRecords()

    @Query("DELETE FROM obligations")
    suspend fun clearAllObligations()

    @Query("DELETE FROM counterparties")
    suspend fun clearAllCounterparties()
}
