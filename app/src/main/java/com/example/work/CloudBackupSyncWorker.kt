package com.example.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.ai.RemoteCloudBackupSyncService
import com.example.core.JalaliCalendarEngine
import com.example.data.TarazinoDatabase
import com.example.data.TarazinoRepository
import com.example.domain.ConnectivityPrivacyEngine
import com.example.domain.ConnectivityPrivacyPolicy
import com.example.domain.OnlineServiceInputsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * WorkManager-managed [CoroutineWorker] for opt-in encrypted cloud backup uploads.
 *
 * Always scheduled with explicit system-friendly [androidx.work.Constraints]:
 * - `setRequiresBatteryNotLow(true)`
 * - `setRequiresStorageNotLow(true)`
 * - `setRequiredNetworkType(NetworkType.CONNECTED or NetworkType.UNMETERED)`
 *
 * Respects Tarazino's strict offline-first privacy policy: before touching the network,
 * it re-verifies that Cloud Sync is actively enabled and credentials are valid.
 */
class CloudBackupSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = TarazinoDatabase.getInstance(applicationContext)
        val repository = TarazinoRepository(applicationContext, db.tarazinoDao())
        val prefs = repository.preferencesState.value

        // Enforce strict opt-in privacy policy inside worker before any network I/O
        if (!ConnectivityPrivacyEngine.effectiveCloudSyncEnabled(prefs.connectivityPrivacy)) {
            return Result.success(
                workDataOf(
                    CloudBackupWorkScheduler.OUT_SUCCESS to false,
                    CloudBackupWorkScheduler.OUT_MESSAGE_FA to
                        "همگام‌سازی ابری در تنظیمات حریم خصوصی غیرفعال است."
                )
            )
        }

        val validation = ConnectivityPrivacyEngine.validateCloudSyncInputs(prefs.onlineInputs)
        if (!validation.isValid) {
            return Result.failure(
                workDataOf(
                    CloudBackupWorkScheduler.OUT_SUCCESS to false,
                    CloudBackupWorkScheduler.OUT_MESSAGE_FA to
                        (validation.errorFa ?: "ورودی‌های سرور همگام‌سازی ابری معتبر نیست.")
                )
            )
        }

        return try {
            val backupJson = repository.exportFullBackupJson()
            val todayJalali = JalaliCalendarEngine.todayJalali()
            val service = RemoteCloudBackupSyncService()
            val outcome = service.uploadEncryptedBackupPayload(
                inputs = prefs.onlineInputs,
                backupJson = backupJson,
                timestampJalali = todayJalali
            )

            if (outcome.success) {
                repository.updatePreferences { current ->
                    current.copy(
                        onlineInputs = current.onlineInputs.copy(
                            lastCloudSyncJalali = todayJalali
                        )
                    )
                }
                Result.success(
                    workDataOf(
                        CloudBackupWorkScheduler.OUT_SUCCESS to true,
                        CloudBackupWorkScheduler.OUT_MESSAGE_FA to outcome.messageFa,
                        CloudBackupWorkScheduler.OUT_LAST_SYNC_JALALI to todayJalali
                    )
                )
            } else {
                val isRetryableServerError = outcome.httpStatusCode == 0 || outcome.httpStatusCode >= 500
                if (isRetryableServerError && runAttemptCount < 2) {
                    Result.retry()
                } else {
                    Result.failure(
                        workDataOf(
                            CloudBackupWorkScheduler.OUT_SUCCESS to false,
                            CloudBackupWorkScheduler.OUT_MESSAGE_FA to outcome.messageFa
                        )
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        CloudBackupWorkScheduler.OUT_SUCCESS to false,
                        CloudBackupWorkScheduler.OUT_MESSAGE_FA to
                            "زمان اتصال به سرور همگام‌سازی به پایان رسید. آدرس سرور و اینترنت را بررسی کنید."
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "CloudBackupSyncWorker failed on attempt $runAttemptCount", e)
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.failure(
                    workDataOf(
                        CloudBackupWorkScheduler.OUT_SUCCESS to false,
                        CloudBackupWorkScheduler.OUT_MESSAGE_FA to
                            "ارسال پشتیبان به سرور ابری ناموفق بود. آدرس سرور و اتصال را بررسی کنید."
                    )
                )
            }
        }
    }

    companion object {
        private const val TAG = "CloudBackupSyncWorker"
    }
}

/**
 * Centralized WorkManager scheduler for opt-in remote cloud backup uploads.
 */
object CloudBackupWorkScheduler {

    const val ONE_TIME_WORK_NAME = "tarazino_cloud_backup_one_time_worker"
    const val PERIODIC_WORK_NAME = "tarazino_cloud_backup_periodic_worker"

    const val OUT_SUCCESS = "cloud_sync_success"
    const val OUT_MESSAGE_FA = "cloud_sync_message_fa"
    const val OUT_LAST_SYNC_JALALI = "cloud_sync_last_jalali"

    fun buildOneTimeWorkRequest(wifiOnly: Boolean = false): OneTimeWorkRequest {
        return OneTimeWorkRequestBuilder<CloudBackupSyncWorker>()
            .setConstraints(TarazinoWorkConstraints.networkBackgroundConstraints(wifiOnly = wifiOnly))
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.ONE_TIME_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun buildPeriodicWorkRequest(wifiOnly: Boolean = false): PeriodicWorkRequest {
        return PeriodicWorkRequestBuilder<CloudBackupSyncWorker>(
            TarazinoWorkConstraints.CLOUD_SYNC_PERIODIC_INTERVAL_HOURS,
            TimeUnit.HOURS,
            TarazinoWorkConstraints.CLOUD_SYNC_PERIODIC_FLEX_HOURS,
            TimeUnit.HOURS
        )
            .setConstraints(TarazinoWorkConstraints.networkBackgroundConstraints(wifiOnly = wifiOnly))
            .setBackoffCriteria(
                TarazinoWorkConstraints.DEFAULT_BACKOFF_POLICY,
                TarazinoWorkConstraints.PERIODIC_BACKOFF_DELAY_MINUTES,
                TarazinoWorkConstraints.DEFAULT_BACKOFF_TIME_UNIT
            )
            .build()
    }

    fun enqueueOneTimeBackupSync(
        context: Context,
        wifiOnly: Boolean = false
    ): UUID {
        val request = buildOneTimeWorkRequest(wifiOnly = wifiOnly)
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
        return request.id
    }

    /**
     * Synchronizes periodic cloud backup WorkManager scheduling with the user's opt-in privacy policy.
     * Cancels any scheduled cloud backup work immediately if cloud sync is disabled or unconfigured.
     */
    fun syncPeriodicSchedule(
        context: Context,
        policy: ConnectivityPrivacyPolicy,
        inputs: OnlineServiceInputsState
    ) {
        runCatching {
            val workManager = WorkManager.getInstance(context.applicationContext)
            val isEnabledAndValid =
                ConnectivityPrivacyEngine.effectiveCloudSyncEnabled(policy) &&
                    ConnectivityPrivacyEngine.validateCloudSyncInputs(inputs).isValid

            if (isEnabledAndValid) {
                val request = buildPeriodicWorkRequest(wifiOnly = policy.wifiOnlyForOnlineFeatures)
                workManager.enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
            } else {
                workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            }
        }
    }

    /**
     * Reads current connectivity policy from preferences and reconciles periodic cloud sync work.
     */
    fun syncPeriodicScheduleFromPreferences(context: Context) {
        runCatching {
            val appCtx = context.applicationContext
            val db = TarazinoDatabase.getInstance(appCtx)
            val repo = TarazinoRepository(appCtx, db.tarazinoDao())
            val prefs = repo.preferencesState.value
            syncPeriodicSchedule(appCtx, prefs.connectivityPrivacy, prefs.onlineInputs)
        }
    }

    fun cancelAllCloudSyncWork(context: Context) {
        runCatching {
            val workManager = WorkManager.getInstance(context.applicationContext)
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            workManager.cancelUniqueWork(ONE_TIME_WORK_NAME)
        }
    }
}
