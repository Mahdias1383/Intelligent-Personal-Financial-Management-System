package com.example.core

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Debug
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference

/**
 * Memory pressure tiers derived from JVM heap utilization and Android system memory signals.
 */
enum class HeapPressureLevel(val labelFa: String, val tagEn: String) {
    OPTIMAL("بهینه و روان", "OPTIMAL"),
    ELEVATED("متوسط (پایش فعال)", "ELEVATED"),
    CRITICAL("فشار حافظه بالا", "CRITICAL")
}

/**
 * Immutable point-in-time snapshot of JVM heap, native heap, and system RAM telemetry.
 */
data class HeapSnapshot(
    val timestampMs: Long,
    val reason: String,
    val usedHeapBytes: Long,
    val allocatedHeapBytes: Long,
    val maxHeapBytes: Long,
    val freeHeapBytes: Long,
    val nativeHeapAllocatedBytes: Long,
    val systemAvailableRamBytes: Long? = null,
    val systemTotalRamBytes: Long? = null,
    val systemLowMemory: Boolean = false,
    val usagePercent: Int,
    val pressureLevel: HeapPressureLevel
) {
    val usedHeapMb: Float get() = usedHeapBytes / BYTES_PER_MB
    val allocatedHeapMb: Float get() = allocatedHeapBytes / BYTES_PER_MB
    val maxHeapMb: Float get() = maxHeapBytes / BYTES_PER_MB
    val freeHeapMb: Float get() = freeHeapBytes / BYTES_PER_MB
    val nativeHeapMb: Float get() = nativeHeapAllocatedBytes / BYTES_PER_MB
    val systemAvailableRamMb: Float? get() = systemAvailableRamBytes?.let { it / BYTES_PER_MB }

    fun formatLogLine(): String {
        val sysPart = if (systemAvailableRamMb != null) {
            String.format(
                Locale.US,
                " | sysAvail=%.1fMB(lowMem=%b)",
                systemAvailableRamMb,
                systemLowMemory
            )
        } else {
            ""
        }
        return String.format(
            Locale.US,
            "[%s] reason=%s | heap=%.1f/%.1fMB (%d%%, alloc=%.1fMB, free=%.1fMB) | native=%.1fMB%s",
            pressureLevel.tagEn,
            reason,
            usedHeapMb,
            maxHeapMb,
            usagePercent,
            allocatedHeapMb,
            freeHeapMb,
            nativeHeapMb,
            sysPart
        )
    }

    companion object {
        const val BYTES_PER_MB: Float = 1024f * 1024f
    }
}

/**
 * Bounded, immutable telemetry state exposed to UI diagnostics and unit tests.
 */
data class MemoryMonitorState(
    val latestSnapshot: HeapSnapshot? = null,
    val peakUsagePercent: Int = 0,
    val sampleCount: Int = 0,
    val trimEventCount: Int = 0,
    val lastTrimLevel: Int? = null,
    val recentHistory: List<HeapSnapshot> = emptyList()
)

/**
 * Raw runtime heap metrics abstraction for testability on JVM without an emulator.
 */
data class RawHeapMetrics(
    val timestampMs: Long,
    val totalMemoryBytes: Long,
    val freeMemoryBytes: Long,
    val maxMemoryBytes: Long,
    val nativeHeapAllocatedBytes: Long,
    val systemAvailableRamBytes: Long? = null,
    val systemTotalRamBytes: Long? = null,
    val systemLowMemory: Boolean = false
)

fun interface HeapMetricsProvider {
    fun readMetrics(): RawHeapMetrics
}

interface MemoryLogger {
    fun log(level: HeapPressureLevel, tag: String, message: String)
}

/**
 * Production Android metrics provider using JVM [Runtime], [Debug.getNativeHeapAllocatedSize],
 * and optional [ActivityManager.MemoryInfo] (holding only applicationContext to prevent leaks).
 */
class AndroidHeapMetricsProvider(
    context: Context? = null
) : HeapMetricsProvider {
    private val appContext: Context? = context?.applicationContext

    override fun readMetrics(): RawHeapMetrics {
        val runtime = Runtime.getRuntime()
        val total = runtime.totalMemory().coerceAtLeast(0L)
        val free = runtime.freeMemory().coerceAtLeast(0L)
        val max = runtime.maxMemory().coerceAtLeast(1L)
        val nativeAllocated = runCatching { Debug.getNativeHeapAllocatedSize() }
            .getOrDefault(0L)
            .coerceAtLeast(0L)

        var sysAvail: Long? = null
        var sysTotal: Long? = null
        var sysLow = false
        appContext?.let { ctx ->
            runCatching {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                if (am != null) {
                    val info = ActivityManager.MemoryInfo()
                    am.getMemoryInfo(info)
                    sysAvail = info.availMem.coerceAtLeast(0L)
                    sysTotal = info.totalMem.coerceAtLeast(0L)
                    sysLow = info.lowMemory
                }
            }
        }

        return RawHeapMetrics(
            timestampMs = System.currentTimeMillis(),
            totalMemoryBytes = total,
            freeMemoryBytes = free,
            maxMemoryBytes = max,
            nativeHeapAllocatedBytes = nativeAllocated,
            systemAvailableRamBytes = sysAvail,
            systemTotalRamBytes = sysTotal,
            systemLowMemory = sysLow
        )
    }
}

/**
 * Default Android Logcat writer that degrades gracefully to stdout/no-op if invoked in JVM tests.
 */
object AndroidMemoryLogger : MemoryLogger {
    override fun log(level: HeapPressureLevel, tag: String, message: String) {
        runCatching {
            when (level) {
                HeapPressureLevel.OPTIMAL -> Log.d(tag, message)
                HeapPressureLevel.ELEVATED -> Log.w(tag, message)
                HeapPressureLevel.CRITICAL -> Log.e(tag, message)
            }
        }
    }
}

/**
 * Core heap monitoring engine with bounded ring buffer, threshold classification,
 * stale-sampling throttling, and memory-pressure trim callbacks.
 */
class MemoryMonitorEngine(
    private val metricsProvider: HeapMetricsProvider,
    private val logger: MemoryLogger = AndroidMemoryLogger,
    val logTag: String = DEFAULT_LOG_TAG,
    val elevatedThresholdPercent: Int = DEFAULT_ELEVATED_THRESHOLD_PERCENT,
    val criticalThresholdPercent: Int = DEFAULT_CRITICAL_THRESHOLD_PERCENT,
    val maxHistorySize: Int = DEFAULT_MAX_HISTORY_SIZE
) {
    private val stateLock = Any()
    private val _state = MutableStateFlow(MemoryMonitorState())
    val state: StateFlow<MemoryMonitorState> = _state.asStateFlow()

    private val trimListeners = CopyOnWriteArrayList<(HeapSnapshot, Int?) -> Unit>()
    @Volatile
    private var lastSampleTimestampMs: Long = 0L

    fun registerTrimListener(listener: (HeapSnapshot, Int?) -> Unit) {
        trimListeners.addIfAbsent(listener)
    }

    fun unregisterTrimListener(listener: (HeapSnapshot, Int?) -> Unit) {
        trimListeners.remove(listener)
    }

    /**
     * Samples current heap usage, logs a formatted telemetry record, updates bounded history,
     * and notifies trim listeners if pressure reaches [HeapPressureLevel.CRITICAL].
     */
    fun sampleAndLog(
        reason: String,
        trimLevel: Int? = null
    ): HeapSnapshot {
        val raw = metricsProvider.readMetrics()
        val usedBytes = (raw.totalMemoryBytes - raw.freeMemoryBytes).coerceAtLeast(0L)
        val maxBytes = raw.maxMemoryBytes.coerceAtLeast(1L)
        val freeFromMaxBytes = (maxBytes - usedBytes).coerceAtLeast(0L)
        val usagePercent = ((usedBytes * 100L) / maxBytes).toInt().coerceIn(0, 100)

        val pressure = classifyPressure(
            usagePercent = usagePercent,
            systemLowMemory = raw.systemLowMemory,
            trimLevel = trimLevel
        )

        val snapshot = HeapSnapshot(
            timestampMs = raw.timestampMs,
            reason = reason,
            usedHeapBytes = usedBytes,
            allocatedHeapBytes = raw.totalMemoryBytes,
            maxHeapBytes = maxBytes,
            freeHeapBytes = freeFromMaxBytes,
            nativeHeapAllocatedBytes = raw.nativeHeapAllocatedBytes,
            systemAvailableRamBytes = raw.systemAvailableRamBytes,
            systemTotalRamBytes = raw.systemTotalRamBytes,
            systemLowMemory = raw.systemLowMemory,
            usagePercent = usagePercent,
            pressureLevel = pressure
        )

        synchronized(stateLock) {
            val prev = _state.value
            val updatedHistory = (prev.recentHistory + snapshot).let { list ->
                if (list.size > maxHistorySize) list.takeLast(maxHistorySize) else list
            }
            _state.value = MemoryMonitorState(
                latestSnapshot = snapshot,
                peakUsagePercent = maxOf(prev.peakUsagePercent, usagePercent),
                sampleCount = prev.sampleCount + 1,
                trimEventCount = if (trimLevel != null) prev.trimEventCount + 1 else prev.trimEventCount,
                lastTrimLevel = trimLevel ?: prev.lastTrimLevel,
                recentHistory = updatedHistory
            )
            lastSampleTimestampMs = raw.timestampMs
        }

        logger.log(pressure, logTag, snapshot.formatLogLine())

        if (pressure == HeapPressureLevel.CRITICAL || trimLevel != null) {
            trimListeners.forEach { listener ->
                runCatching { listener(snapshot, trimLevel) }
            }
        }

        return snapshot
    }

    /**
     * Samples only if at least [minIntervalMs] have elapsed since the previous sample,
     * preventing log/allocation spam during rapid user interactions.
     */
    fun sampleIfStale(
        reason: String,
        minIntervalMs: Long = DEFAULT_MIN_SAMPLE_INTERVAL_MS
    ): HeapSnapshot? {
        val now = metricsProvider.readMetrics().timestampMs
        if (lastSampleTimestampMs > 0L && (now - lastSampleTimestampMs) < minIntervalMs) {
            return null
        }
        return sampleAndLog(reason = reason)
    }

    /**
     * Records an Android [ComponentCallbacks2.onTrimMemory] event and logs heap state immediately.
     */
    fun onSystemTrimMemory(level: Int): HeapSnapshot {
        return sampleAndLog(
            reason = "trim_memory_level_$level",
            trimLevel = level
        )
    }

    fun classifyPressure(
        usagePercent: Int,
        systemLowMemory: Boolean,
        trimLevel: Int?
    ): HeapPressureLevel {
        val isSevereTrim = trimLevel != null && (
            trimLevel >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                trimLevel == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
            )
        return when {
            usagePercent >= criticalThresholdPercent || systemLowMemory || isSevereTrim ->
                HeapPressureLevel.CRITICAL
            usagePercent >= elevatedThresholdPercent || trimLevel != null ->
                HeapPressureLevel.ELEVATED
            else -> HeapPressureLevel.OPTIMAL
        }
    }

    companion object {
        const val DEFAULT_LOG_TAG: String = "TarazinoMemory"
        const val DEFAULT_ELEVATED_THRESHOLD_PERCENT: Int = 65
        const val DEFAULT_CRITICAL_THRESHOLD_PERCENT: Int = 80
        const val DEFAULT_MAX_HISTORY_SIZE: Int = 16
        const val DEFAULT_MIN_SAMPLE_INTERVAL_MS: Long = 5_000L
    }
}

/**
 * App-wide lifecycle-aware Memory Monitoring Utility for Tarazino.
 *
 * - Samples and logs JVM heap + native heap + system RAM under tag `TarazinoMemory`.
 * - Runs low-frequency periodic sampling ONLY while foregrounded (`ON_START`..`ON_STOP`)
 *   to avoid any background CPU or battery overhead on lower-end devices.
 * - Hooks Android [ComponentCallbacks2.onTrimMemory] to log pressure spikes and invoke
 *   registered cache-trimming listeners (e.g., [com.example.ui.animation.AnimationController.trimIdleChannels]).
 */
object MemoryMonitor {
    private val engineRef = AtomicReference(
        MemoryMonitorEngine(metricsProvider = AndroidHeapMetricsProvider(null))
    )

    val state: StateFlow<MemoryMonitorState>
        get() = engineRef.get().state

    fun sampleNow(reason: String = "manual_sample"): HeapSnapshot {
        return engineRef.get().sampleAndLog(reason = reason)
    }

    fun sampleIfStale(
        reason: String,
        minIntervalMs: Long = MemoryMonitorEngine.DEFAULT_MIN_SAMPLE_INTERVAL_MS
    ): HeapSnapshot? {
        return engineRef.get().sampleIfStale(reason = reason, minIntervalMs = minIntervalMs)
    }

    fun registerTrimListener(listener: (HeapSnapshot, Int?) -> Unit) {
        engineRef.get().registerTrimListener(listener)
    }

    fun unregisterTrimListener(listener: (HeapSnapshot, Int?) -> Unit) {
        engineRef.get().unregisterTrimListener(listener)
    }

    /**
     * Attaches lifecycle-aware foreground heap monitoring and [ComponentCallbacks2] tracking
     * to [activity]. Safe to call in `onCreate`; automatically unregisters on `onDestroy`.
     */
    fun attachToActivity(
        activity: ComponentActivity,
        sampleIntervalMs: Long = DEFAULT_FOREGROUND_SAMPLE_INTERVAL_MS
    ) {
        val appContext = activity.applicationContext
        val previousListeners = mutableListOf<(HeapSnapshot, Int?) -> Unit>()
        // Upgrade provider with applicationContext so ActivityManager.MemoryInfo is included
        val currentEngine = engineRef.get()
        if (currentEngine.state.value.sampleCount == 0) {
            val upgraded = MemoryMonitorEngine(
                metricsProvider = AndroidHeapMetricsProvider(appContext)
            )
            engineRef.compareAndSet(currentEngine, upgraded)
        }

        val componentCallbacks = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                engineRef.get().onSystemTrimMemory(level)
            }

            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {
                engineRef.get().onSystemTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
            }
        }

        appContext.registerComponentCallbacks(componentCallbacks)
        var samplingJob: Job? = null

        val lifecycleObserver = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                engineRef.get().sampleIfStale(reason = "foreground_start", minIntervalMs = 2_000L)
                samplingJob?.cancel()
                samplingJob = activity.lifecycleScope.launch(Dispatchers.Default) {
                    while (isActive) {
                        delay(sampleIntervalMs)
                        try {
                            engineRef.get().sampleAndLog(reason = "foreground_periodic")
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Throwable) {
                            // Never allow telemetry to disrupt UI execution
                        }
                    }
                }
            }

            override fun onStop(owner: LifecycleOwner) {
                samplingJob?.cancel()
                samplingJob = null
            }

            override fun onDestroy(owner: LifecycleOwner) {
                samplingJob?.cancel()
                samplingJob = null
                runCatching { appContext.unregisterComponentCallbacks(componentCallbacks) }
                activity.lifecycle.removeObserver(this)
                previousListeners.clear()
            }
        }

        activity.lifecycle.addObserver(lifecycleObserver)
        engineRef.get().sampleAndLog(reason = "activity_create")
    }

    const val DEFAULT_FOREGROUND_SAMPLE_INTERVAL_MS: Long = 30_000L

    /**
     * Evaluates measured frame-timing and heap metrics against entry-level device limits
     * (60fps / 16.67ms frame budget and low-RAM heap ceiling).
     */
    fun evaluateEntryLevelBudget(
        p95FrameDurationCpuMs: Double,
        p99FrameOverrunMs: Double,
        snapshot: HeapSnapshot,
        limits: EntryLevelPerformanceBudget = EntryLevelPerformanceBudget()
    ): PerformanceBudgetEvaluation {
        val frameCpuWithinLimit = p95FrameDurationCpuMs <= limits.maxP95FrameDurationCpuMs
        val frameOverrunWithinLimit = p99FrameOverrunMs <= limits.maxP99FrameOverrunMs
        val heapPercentWithinLimit = snapshot.usagePercent < limits.maxHeapUsagePercent
        val heapMbWithinLimit = snapshot.usedHeapMb <= limits.maxUsedHeapMb
        return PerformanceBudgetEvaluation(
            frameCpuWithinLimit = frameCpuWithinLimit,
            frameOverrunWithinLimit = frameOverrunWithinLimit,
            heapPercentWithinLimit = heapPercentWithinLimit,
            heapMbWithinLimit = heapMbWithinLimit
        )
    }
}

/**
 * Target performance guardrails for entry-level Android hardware (60Hz displays, 2-4GB RAM).
 */
data class EntryLevelPerformanceBudget(
    val maxP95FrameDurationCpuMs: Double = 16.67,
    val maxP99FrameOverrunMs: Double = 8.0,
    val maxHeapUsagePercent: Int = MemoryMonitorEngine.DEFAULT_CRITICAL_THRESHOLD_PERCENT,
    val maxUsedHeapMb: Float = 128f
)

data class PerformanceBudgetEvaluation(
    val frameCpuWithinLimit: Boolean,
    val frameOverrunWithinLimit: Boolean,
    val heapPercentWithinLimit: Boolean,
    val heapMbWithinLimit: Boolean
) {
    val withinAllBudgets: Boolean
        get() = frameCpuWithinLimit &&
            frameOverrunWithinLimit &&
            heapPercentWithinLimit &&
            heapMbWithinLimit
}

