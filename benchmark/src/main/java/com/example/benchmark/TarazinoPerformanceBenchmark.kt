package com.example.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Jetpack Macrobenchmark performance suite for Tarazino targeting entry-level Android devices.
 *
 * Monitors:
 * - Cold startup latency (`timeToInitialDisplayMs`, `timeToFullDisplayMs`) via [StartupTimingMetric]
 * - Frame pacing & jank (`frameDurationCpuMs`, `frameOverrunMs` at P50/P90/P95/P99 against
 *   the 16.67ms 60fps deadline) via [FrameTimingMetric]
 * - Peak heap, anonymous RSS, file RSS, and GPU memory footprint via [MemoryUsageMetric]
 *
 * Run on a physical device with:
 * `gradle :benchmark:connectedBenchmarkAndroidTest`
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class TarazinoPerformanceBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    /**
     * Measures cold startup time, initial frame pacing, and peak memory footprint from a fresh
     * process launch using partial AOT compilation (representative of real-world installed APKs).
     */
    @Test
    fun startupFrameTimingAndMemoryFootprint() {
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(
                StartupTimingMetric(),
                FrameTimingMetric(),
                MemoryUsageMetric(mode = MemoryUsageMetric.Mode.Max)
            ),
            compilationMode = CompilationMode.Partial(),
            iterations = BENCHMARK_ITERATIONS,
            startupMode = StartupMode.COLD,
            setupBlock = {
                pressHome()
            }
        ) {
            startActivityAndWait()
            device.wait(Until.hasObject(By.res(DASHBOARD_LIST_TAG)), UI_WAIT_TIMEOUT_MS)
            device.waitForIdle()
        }
    }

    /**
     * Measures 60fps frame stability (`frameDurationCpuMs` / `frameOverrunMs`) and memory ceiling
     * while scrolling the primary Dashboard `LazyColumn` up and down.
     */
    @Test
    fun dashboardLazyColumnScrollFrameRatesAndMemory() {
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(
                FrameTimingMetric(),
                MemoryUsageMetric(mode = MemoryUsageMetric.Mode.Max)
            ),
            compilationMode = CompilationMode.Partial(),
            iterations = BENCHMARK_ITERATIONS,
            startupMode = StartupMode.WARM,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                device.wait(Until.hasObject(By.res(DASHBOARD_LIST_TAG)), UI_WAIT_TIMEOUT_MS)
                device.waitForIdle()
            }
        ) {
            val dashboardList = device.findObject(By.res(DASHBOARD_LIST_TAG))
            if (dashboardList != null) {
                dashboardList.setGestureMargin(device.displayWidth / 5)
                repeat(2) {
                    dashboardList.fling(Direction.DOWN)
                    device.waitForIdle()
                }
                repeat(2) {
                    dashboardList.fling(Direction.UP)
                    device.waitForIdle()
                }
            }
        }
    }

    /**
     * Measures spring-driven screen transitions and memory growth while cycling through all 4
     * bottom navigation tabs (`Dashboard` -> `Portfolio Tree` -> `Intelligence` -> `Reports/Settings`).
     */
    @Test
    fun tabNavigationTransitionsFrameRatesAndMemory() {
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(
                FrameTimingMetric(),
                MemoryUsageMetric(mode = MemoryUsageMetric.Mode.Max)
            ),
            compilationMode = CompilationMode.Partial(),
            iterations = BENCHMARK_ITERATIONS,
            startupMode = StartupMode.WARM,
            setupBlock = {
                pressHome()
                startActivityAndWait()
                device.wait(Until.hasObject(By.res(DASHBOARD_LIST_TAG)), UI_WAIT_TIMEOUT_MS)
                device.waitForIdle()
            }
        ) {
            val tabSequence = listOf(
                "bottom_nav_portfolio_tree" to "tree_portfolio_screen",
                "bottom_nav_intelligence" to "intelligence_screen",
                "bottom_nav_reports_settings" to "reports_and_settings_screen",
                "bottom_nav_dashboard" to DASHBOARD_LIST_TAG
            )
            tabSequence.forEach { (tabTag, screenTag) ->
                val tabButton = device.findObject(By.res(tabTag))
                if (tabButton != null) {
                    tabButton.click()
                    device.wait(Until.hasObject(By.res(screenTag)), UI_WAIT_TIMEOUT_MS)
                    device.waitForIdle()
                }
            }
        }
    }

    companion object {
        const val TARGET_PACKAGE = "com.aistudio.tarazino.fntk"
        const val DASHBOARD_LIST_TAG = "dashboard_screen"
        const val BENCHMARK_ITERATIONS = 5
        const val UI_WAIT_TIMEOUT_MS = 5_000L

        // Reference entry-level device performance budgets (60fps target, 2-4GB RAM class)
        const val ENTRY_LEVEL_FRAME_BUDGET_MS = 16.67
        const val ENTRY_LEVEL_MAX_HEAP_MB = 128L
        const val ENTRY_LEVEL_MAX_RSS_ANON_MB = 180L
    }
}
