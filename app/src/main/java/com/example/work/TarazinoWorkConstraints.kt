package com.example.work

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import java.util.concurrent.TimeUnit

/**
 * Centralized Jetpack WorkManager constraints and backoff policy for all background
 * operations in Tarazino.
 *
 * Enforces system-friendly resource constraints across every local and network worker:
 * - [Constraints.Builder.setRequiresBatteryNotLow] (`true`) so background jobs never drain
 *   a low battery or trigger aggressive OEM throttling (e.g., Xiaomi MIUI / HyperOS).
 * - [Constraints.Builder.setRequiresStorageNotLow] (`true`) so database/cache writes and
 *   backups never contend with system storage pressure.
 * - [Constraints.Builder.setRequiredNetworkType] (`CONNECTED` or `UNMETERED`) for opt-in
 *   cloud backup workers so WorkManager schedules uploads cleanly when connectivity is ready.
 */
object TarazinoWorkConstraints {

    const val DEFAULT_PERIODIC_INTERVAL_HOURS: Long = 12L
    const val DEFAULT_PERIODIC_FLEX_HOURS: Long = 3L
    const val CLOUD_SYNC_PERIODIC_INTERVAL_HOURS: Long = 24L
    const val CLOUD_SYNC_PERIODIC_FLEX_HOURS: Long = 4L

    const val PERIODIC_BACKOFF_DELAY_MINUTES: Long = 30L
    const val ONE_TIME_BACKOFF_DELAY_MINUTES: Long = 15L
    val DEFAULT_BACKOFF_POLICY: BackoffPolicy = BackoffPolicy.EXPONENTIAL
    val DEFAULT_BACKOFF_TIME_UNIT: TimeUnit = TimeUnit.MINUTES

    /**
     * Explicit constraints for all offline / local background workers
     * (installment reminders, goal threshold checks, and home screen widget sync).
     */
    fun localBackgroundConstraints(): Constraints =
        Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .build()

    /**
     * Explicit constraints for opt-in network background workers (remote cloud backup sync).
     */
    fun networkBackgroundConstraints(wifiOnly: Boolean = false): Constraints =
        Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiresStorageNotLow(true)
            .setRequiredNetworkType(
                if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()
}
