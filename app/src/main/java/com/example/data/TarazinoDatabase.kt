package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicReference

@Database(
    entities = [
        CounterpartyEntity::class,
        ObligationEntity::class,
        InstallmentEntity::class,
        LedgerSubRecordEntity::class,
        EventEntity::class,
        BudgetCategoryEntity::class,
        SavingsGoalEntity::class,
        RecurringBillEntity::class,
        DebtPayoffGoalEntity::class,
        NetWorthSnapshotEntity::class,
        LoanCategoryEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class TarazinoDatabase : RoomDatabase() {
    abstract fun tarazinoDao(): TarazinoDao

    companion object {
        private const val DATABASE_NAME = "tarazino_offline_vault.db"

        @Volatile
        private var INSTANCE: TarazinoDatabase? = null

        /**
         * Coordinates debug-only first-launch seeding between Room's [RoomDatabase.Callback.onCreate]
         * and [TarazinoRepository.ensureSeedDataLoadedIfFirstLaunch] so sample records are never duplicated.
         */
        internal val seedMutex: Mutex = Mutex()

        /**
         * Returns `true` strictly for `debug` builds where [BuildConfig.ENABLE_SAMPLE_DATA] is `true`.
         * In `release` builds both [BuildConfig.DEBUG] and [BuildConfig.ENABLE_SAMPLE_DATA] are
         * compile-time `false`, guaranteeing that production APKs start with an empty, clean schema.
         */
        fun shouldSeedSampleData(
            isDebugBuild: Boolean = BuildConfig.DEBUG,
            enableSampleDataFlag: Boolean = BuildConfig.ENABLE_SAMPLE_DATA
        ): Boolean = isDebugBuild && enableSampleDataFlag

        /**
         * Preserves existing user data when upgrading from schema v1 to v2 by creating the `events`
         * table and its indices in place.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `dateJalali` TEXT NOT NULL,
                        `amountToman` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `obligationId` INTEGER,
                        `installmentId` INTEGER,
                        `counterpartyName` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtJalali` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_events_dateJalali` ON `events` (`dateJalali`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_events_obligationId` ON `events` (`obligationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_events_installmentId` ON `events` (`installmentId`)")
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v2 to v3 by creating the
         * `budget_categories` table and its Jalali year-month index in place.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budget_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `yearMonthJalali` TEXT NOT NULL,
                        `monthlyLimitToman` INTEGER NOT NULL,
                        `actualSpentToman` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtJalali` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_budget_categories_yearMonthJalali` ON `budget_categories` (`yearMonthJalali`)"
                )
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v3 to v4 by creating the
         * `savings_goals` table and its indices in place.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `targetAmountToman` INTEGER NOT NULL,
                        `savedAmountToman` INTEGER NOT NULL,
                        `monthlyContributionTargetToman` INTEGER NOT NULL,
                        `targetDateJalali` TEXT NOT NULL,
                        `linkedBudgetCategoryId` INTEGER,
                        `notes` TEXT NOT NULL,
                        `createdAtJalali` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_savings_goals_linkedBudgetCategoryId` ON `savings_goals` (`linkedBudgetCategoryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_savings_goals_targetDateJalali` ON `savings_goals` (`targetDateJalali`)"
                )
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v4 to v5 by creating the
         * `recurring_bills` table and its indices in place.
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_bills` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `amountToman` INTEGER NOT NULL,
                        `billingCycle` TEXT NOT NULL,
                        `dueDayOfMonth` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `autoDeductFromBudget` INTEGER NOT NULL,
                        `lastPaidYearMonthJalali` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtJalali` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recurring_bills_category` ON `recurring_bills` (`category`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_recurring_bills_dueDayOfMonth` ON `recurring_bills` (`dueDayOfMonth`)"
                )
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v5 to v6 by creating the
         * `debt_payoff_goals` table and its unique obligation + target date indices in place.
         */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debt_payoff_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `obligationId` INTEGER NOT NULL,
                        `targetPayoffDateJalali` TEXT NOT NULL,
                        `monthlyCommitmentToman` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAtJalali` TEXT NOT NULL,
                        `updatedAtJalali` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_debt_payoff_goals_obligationId` ON `debt_payoff_goals` (`obligationId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_debt_payoff_goals_targetPayoffDateJalali` ON `debt_payoff_goals` (`targetPayoffDateJalali`)"
                )
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v6 to v7 by creating the
         * `net_worth_snapshots` table and its unique Jalali year-month index in place.
         */
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `net_worth_snapshots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `yearMonthJalali` TEXT NOT NULL,
                        `cashAndBankToman` INTEGER NOT NULL,
                        `investmentsAndGoldToman` INTEGER NOT NULL,
                        `propertyAndOtherAssetsToman` INTEGER NOT NULL,
                        `extraLiabilitiesToman` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `recordedAtJalali` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_net_worth_snapshots_yearMonthJalali` ON `net_worth_snapshots` (`yearMonthJalali`)"
                )
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v7 to v8 by creating the
         * `loan_categories` table for custom loan/installment categories & color labels and
         * adding the nullable `customCategoryId` column to `obligations`.
         */
        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loan_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `baseObligationCategory` TEXT NOT NULL,
                        `isBuiltIn` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_loan_categories_sortOrder` ON `loan_categories` (`sortOrder`)"
                )
                db.execSQL(
                    "ALTER TABLE `obligations` ADD COLUMN `customCategoryId` INTEGER"
                )
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v8 to v9 by adding
         * `receiptAttachmentUri` and `receiptAttachmentLabel` columns to `installments`
         * for inline payment receipt photo/PDF attachments in the payment history log.
         */
        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `installments` ADD COLUMN `receiptAttachmentUri` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `installments` ADD COLUMN `receiptAttachmentLabel` TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        /**
         * Preserves existing user data when upgrading from schema v9 to v10 by adding
         * `ownershipScope`, `customTagLabel`, and `customTagColorHex` columns to `obligations`
         * so active loans can carry custom color tags and custom labels (Personal / Business / Shared / Custom).
         */
        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `obligations` ADD COLUMN `ownershipScope` TEXT NOT NULL DEFAULT 'PERSONAL'"
                )
                db.execSQL(
                    "ALTER TABLE `obligations` ADD COLUMN `customTagLabel` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `obligations` ADD COLUMN `customTagColorHex` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * Returns `true` only when every Room table in the schema contains zero rows.
         */
        suspend fun isDatabaseEmpty(dao: TarazinoDao): Boolean {
            return dao.getAllCounterpartiesOnce().isEmpty() &&
                dao.getAllObligationsOnce().isEmpty() &&
                dao.getAllInstallmentsOnce().isEmpty() &&
                dao.getAllSubRecordsOnce().isEmpty() &&
                dao.getAllEventsOnce().isEmpty() &&
                dao.getAllBudgetCategoriesOnce().isEmpty() &&
                dao.getAllSavingsGoalsOnce().isEmpty() &&
                dao.getAllRecurringBillsOnce().isEmpty() &&
                dao.getAllDebtPayoffGoalsOnce().isEmpty() &&
                dao.getAllNetWorthSnapshotsOnce().isEmpty() &&
                dao.getAllLoanCategoriesOnce().isEmpty()
        }

        fun getInstance(context: Context): TarazinoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(
                    context = context.applicationContext,
                    inMemory = false,
                    // Explicit compile-time BuildConfig.ENABLE_SAMPLE_DATA + BuildConfig.DEBUG gate
                    enableSampleData = BuildConfig.ENABLE_SAMPLE_DATA && BuildConfig.DEBUG
                ).also { INSTANCE = it }
            }
        }

        /**
         * Builds an isolated in-memory Room instance for automated verification of both
         * `debug` (auto-seeded when `ENABLE_SAMPLE_DATA = true`) and `release` (strictly empty
         * schema with no seed callback attached) database initialization paths.
         */
        internal fun createInMemoryForVerification(
            context: Context,
            isDebugBuild: Boolean,
            enableSampleDataFlag: Boolean = isDebugBuild,
            seedDispatcher: CoroutineDispatcher = Dispatchers.IO,
            allowMainThreadQueries: Boolean = true
        ): TarazinoDatabase {
            return buildDatabase(
                context = context.applicationContext,
                inMemory = true,
                enableSampleData = shouldSeedSampleData(isDebugBuild, enableSampleDataFlag),
                seedDispatcher = seedDispatcher,
                allowMainThreadQueries = allowMainThreadQueries
            )
        }

        private fun buildDatabase(
            context: Context,
            inMemory: Boolean,
            enableSampleData: Boolean,
            seedDispatcher: CoroutineDispatcher = Dispatchers.IO,
            allowMainThreadQueries: Boolean = false
        ): TarazinoDatabase {
            val builder = if (inMemory) {
                Room.inMemoryDatabaseBuilder(context, TarazinoDatabase::class.java)
            } else {
                Room.databaseBuilder(
                    context,
                    TarazinoDatabase::class.java,
                    DATABASE_NAME
                ).setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
            }

            if (allowMainThreadQueries) {
                builder.allowMainThreadQueries()
            }
            builder.addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10
            )
            builder.fallbackToDestructiveMigration(dropAllTables = true)

            val dbRef = AtomicReference<TarazinoDatabase?>(null)

            // Strictly attach the Room onCreate seed callback ONLY for debug builds with
            // BuildConfig.ENABLE_SAMPLE_DATA == true. Release builds never attach any seed callback
            // and initialize with a clean, completely empty Room schema.
            if (enableSampleData) {
                builder.addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            if (!enableSampleData) return
                            CoroutineScope(SupervisorJob() + seedDispatcher).launch {
                                val targetDb = dbRef.get() ?: INSTANCE ?: return@launch
                                seedMutex.withLock {
                                    val dao = targetDb.tarazinoDao()
                                    if (isDatabaseEmpty(dao)) {
                                        SeedDataEngine.populateRealisticIranianSeedData(
                                            dao = dao,
                                            allowSampleSeed = enableSampleData
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }

            return builder.build().also { dbRef.set(it) }
        }
    }
}
