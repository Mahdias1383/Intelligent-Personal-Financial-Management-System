package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        CounterpartyEntity::class,
        ObligationEntity::class,
        InstallmentEntity::class,
        LedgerSubRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TarazinoDatabase : RoomDatabase() {
    abstract fun tarazinoDao(): TarazinoDao

    companion object {
        @Volatile
        private var INSTANCE: TarazinoDatabase? = null

        /**
         * Coordinates debug-only first-launch seeding between Room's [RoomDatabase.Callback.onCreate]
         * and [TarazinoRepository.ensureSeedDataLoadedIfFirstLaunch] so sample records are never duplicated.
         */
        internal val seedMutex: Mutex = Mutex()

        /**
         * Returns `true` strictly for `debug` builds where [BuildConfig.ENABLE_SAMPLE_DATA] is enabled.
         * In `release` builds both flags are compile-time `false`, ensuring R8 strips sample triggers
         * and the production APK always starts with an empty Room database.
         */
        fun shouldSeedSampleData(
            isDebugBuild: Boolean = BuildConfig.DEBUG,
            enableSampleDataFlag: Boolean = BuildConfig.ENABLE_SAMPLE_DATA
        ): Boolean = isDebugBuild && enableSampleDataFlag

        fun getInstance(context: Context): TarazinoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(
                    context = context.applicationContext,
                    inMemory = false,
                    enableSampleData = shouldSeedSampleData()
                ).also { INSTANCE = it }
            }
        }

        /**
         * Builds an isolated in-memory Room instance for automated verification of both
         * `debug` (auto-seeded) and `release` (strictly empty) database initialization paths.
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
                    "tarazino_offline_vault.db"
                ).setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
            }

            if (allowMainThreadQueries) {
                builder.allowMainThreadQueries()
            }
            builder.fallbackToDestructiveMigration(dropAllTables = true)

            var dbRef: TarazinoDatabase? = null
            // Conditionally import sample data ONLY when build type is 'debug'
            if (enableSampleData) {
                builder.addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(SupervisorJob() + seedDispatcher).launch {
                                val targetDb = dbRef ?: INSTANCE ?: return@launch
                                seedMutex.withLock {
                                    val dao = targetDb.tarazinoDao()
                                    if (dao.getAllCounterpartiesOnce().isEmpty()) {
                                        SeedDataEngine.populateRealisticIranianSeedData(dao)
                                    }
                                }
                            }
                        }
                    }
                )
            }

            return builder.build().also { dbRef = it }
        }
    }
}
