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
import java.util.concurrent.atomic.AtomicReference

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
         * Returns `true` only when every Room table in the schema contains zero rows.
         */
        suspend fun isDatabaseEmpty(dao: TarazinoDao): Boolean {
            return dao.getAllCounterpartiesOnce().isEmpty() &&
                dao.getAllObligationsOnce().isEmpty() &&
                dao.getAllInstallmentsOnce().isEmpty() &&
                dao.getAllSubRecordsOnce().isEmpty()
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
