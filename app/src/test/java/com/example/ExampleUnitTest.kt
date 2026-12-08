package com.example

import com.example.core.CurrencyUnit
import com.example.core.JalaliCalendarEngine
import com.example.core.PersianCurrencyEngine
import com.example.core.SecurityVaultEngine
import com.example.data.PaymentInterval
import com.example.domain.InstallmentScheduleEngine
import com.example.domain.QaDiagnosticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun verifyAll10QaDiagnosticSuitesPass() {
        val results = QaDiagnosticsEngine.runAll10DiagnosticSuites()
        assertEquals(10, results.size)
        results.forEach { suite ->
            assertTrue("Suite ${suite.suiteId} (${suite.titleFa}) failed: ${suite.detailFa}", suite.passed)
        }
    }

    @Test
    fun verifyJalaliMonthClampingAndPersianWordifier() {
        assertEquals("1405/07/30", JalaliCalendarEngine.addJalaliMonths("1405/06/31", 1, anchorDay = 31))
        assertEquals("1405/12/29", JalaliCalendarEngine.addJalaliMonths("1405/06/31", 6, anchorDay = 31))
        assertEquals(
            "پانزده میلیون و چهارصد هزار تومان",
            PersianCurrencyEngine.amountToPersianWords(15_400_000L, CurrencyUnit.TOMAN)
        )
    }

    @Test
    fun verifyExactInstallmentIntegerSplitAndPinHash() {
        val schedule = InstallmentScheduleEngine.generateAutoInstallments(
            obligationId = 1L,
            titlePrefix = "وام تست",
            netPayableToman = 25_000_000L,
            installmentCount = 6,
            firstDueDateJalali = "1405/08/01",
            interval = PaymentInterval.MONTHLY,
            todayJalali = "1405/08/01"
        )
        assertEquals(25_000_000L, schedule.sumOf { it.amountToman })

        val pinHash = SecurityVaultEngine.hashWithSalt("۲۵۸۰")
        assertTrue(SecurityVaultEngine.verifyPin("2580", pinHash))
    }

    @Test
    fun verifyTarazinoMotionSpecsExplicitSpringConfigurations() {
        val bouncy = com.example.ui.components.TarazinoMotionSpecs.fluidBouncySpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, bouncy.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, bouncy.stiffness, 0.0001f)
        assertEquals(0.005f, bouncy.visibilityThreshold ?: 0f, 0.0001f)

        val bouncyOffset = com.example.ui.components.TarazinoMotionSpecs.fluidBouncyIntOffsetSpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, bouncyOffset.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, bouncyOffset.stiffness, 0.0001f)

        val bouncySize = com.example.ui.components.TarazinoMotionSpecs.fluidBouncyIntSizeSpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, bouncySize.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, bouncySize.stiffness, 0.0001f)

        val press = com.example.ui.components.TarazinoMotionSpecs.pressScaleSpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, press.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, press.stiffness, 0.0001f)
        assertEquals(0.004f, press.visibilityThreshold ?: 0f, 0.0001f)

        val control = com.example.ui.components.TarazinoMotionSpecs.snappyControlSpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, control.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, control.stiffness, 0.0001f)
        assertEquals(0.005f, control.visibilityThreshold ?: 0f, 0.0001f)

        val chart = com.example.ui.components.TarazinoMotionSpecs.chartSweepSpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, chart.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, chart.stiffness, 0.0001f)
        assertEquals(0.005f, chart.visibilityThreshold ?: 0f, 0.0001f)

        val flip = com.example.ui.components.TarazinoMotionSpecs.cardFlipSpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, flip.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, flip.stiffness, 0.0001f)
        assertEquals(0.5f, flip.visibilityThreshold ?: 0f, 0.0001f)

        val spotlight = com.example.ui.components.TarazinoMotionSpecs.spotlightGlideSpring()
        assertEquals(androidx.compose.animation.core.Spring.DampingRatioMediumBouncy, spotlight.dampingRatio, 0.0001f)
        assertEquals(androidx.compose.animation.core.Spring.StiffnessLow, spotlight.stiffness, 0.0001f)
        assertEquals(0.5f, spotlight.visibilityThreshold ?: 0f, 0.0001f)
    }

    @Test
    fun verifyCentralAnimationControllerSpecsAndChannelReuse() {
        val controller = com.example.ui.animation.AnimationController(
            maxConcurrentSprings = 4,
            initialReducedMotion = false
        )
        assertEquals(
            androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            controller.floatSpringSpec.dampingRatio,
            0.0001f
        )
        assertEquals(
            androidx.compose.animation.core.Spring.StiffnessLow,
            controller.floatSpringSpec.stiffness,
            0.0001f
        )
        assertTrue(controller.shouldAnimate(com.example.ui.animation.AnimationPriority.PRIMARY))
        assertTrue(controller.shouldAnimate(com.example.ui.animation.AnimationPriority.SECONDARY))

        val ch1 = controller.acquireFloatChannel("dashboard_subtab", initialValue = 1f)
        val ch2 = controller.acquireFloatChannel("dashboard_subtab", initialValue = 0f)
        assertTrue(ch1 === ch2)
        assertEquals(1f, ch1.value, 0.0001f)

        val navCh1 = controller.acquireNavigationChannel(
            com.example.ui.animation.AnimationController.CHANNEL_MAIN_TAB_NAV
        )
        val navCh2 = controller.acquireNavigationChannel(
            com.example.ui.animation.AnimationController.CHANNEL_MAIN_TAB_NAV
        )
        assertTrue(navCh1 === navCh2)
        assertEquals(1f, navCh1.progress.value, 0.0001f)

        val tabSelActive = controller.acquireTabSelectionChannel("DASHBOARD", initialSelected = true)
        val tabSelActiveReused = controller.acquireTabSelectionChannel("DASHBOARD", initialSelected = false)
        assertTrue(tabSelActive === tabSelActiveReused)
        assertEquals(1f, tabSelActive.value, 0.0001f)

        val tabSelInactive = controller.acquireTabSelectionChannel("INTELLIGENCE", initialSelected = false)
        assertEquals(0f, tabSelInactive.value, 0.0001f)

        val reducedController = com.example.ui.animation.AnimationController(
            initialReducedMotion = true
        )
        assertTrue(!reducedController.shouldAnimate(com.example.ui.animation.AnimationPriority.PRIMARY))
        assertTrue(!reducedController.shouldAnimate(com.example.ui.animation.AnimationPriority.SECONDARY))

        kotlinx.coroutines.runBlocking {
            reducedController.triggerScreenTransition(
                channelKey = com.example.ui.animation.AnimationController.CHANNEL_TREE_DRILL_NAV,
                direction = 1,
                snapFrom = 0f,
                targetValue = 1f
            )
            val reducedNav = reducedController.acquireNavigationChannel(
                com.example.ui.animation.AnimationController.CHANNEL_TREE_DRILL_NAV
            )
            assertEquals(1f, reducedNav.progress.value, 0.0001f)
            assertEquals(1f, reducedNav.slideDirection, 0.0001f)

            reducedController.animateOverlayTransition(
                channelKey = com.example.ui.animation.AnimationController.CHANNEL_OVERLAY_CONNECTIVITY,
                visible = true
            )
            assertEquals(
                1f,
                reducedController.acquireFloatChannel(
                    com.example.ui.animation.AnimationController.CHANNEL_OVERLAY_CONNECTIVITY
                ).value,
                0.0001f
            )
            reducedController.animateOverlayTransition(
                channelKey = com.example.ui.animation.AnimationController.CHANNEL_OVERLAY_CONNECTIVITY,
                visible = false
            )
            assertEquals(
                0f,
                reducedController.acquireFloatChannel(
                    com.example.ui.animation.AnimationController.CHANNEL_OVERLAY_CONNECTIVITY
                ).value,
                0.0001f
            )
        }
    }

    @Test
    fun verifyAllBackgroundWorkManagerConstraints() {
        val localConstraints = com.example.work.TarazinoWorkConstraints.localBackgroundConstraints()
        assertTrue(localConstraints.requiresBatteryNotLow())
        assertTrue(localConstraints.requiresStorageNotLow())

        val connectedConstraints =
            com.example.work.TarazinoWorkConstraints.networkBackgroundConstraints(wifiOnly = false)
        assertTrue(connectedConstraints.requiresBatteryNotLow())
        assertTrue(connectedConstraints.requiresStorageNotLow())
        assertEquals(androidx.work.NetworkType.CONNECTED, connectedConstraints.requiredNetworkType)

        val wifiConstraints =
            com.example.work.TarazinoWorkConstraints.networkBackgroundConstraints(wifiOnly = true)
        assertTrue(wifiConstraints.requiresBatteryNotLow())
        assertTrue(wifiConstraints.requiresStorageNotLow())
        assertEquals(androidx.work.NetworkType.UNMETERED, wifiConstraints.requiredNetworkType)

        // Verify every WorkRequest builder across notifications, widgets, and cloud backup
        val shamsiPeriodic =
            com.example.notification.ShamsiInstallmentNotificationManager.buildPeriodicWorkRequest()
        assertTrue(shamsiPeriodic.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(shamsiPeriodic.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, shamsiPeriodic.workSpec.backoffPolicy)

        val shamsiImmediate =
            com.example.notification.ShamsiInstallmentNotificationManager.buildImmediateWorkRequest()
        assertTrue(shamsiImmediate.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(shamsiImmediate.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, shamsiImmediate.workSpec.backoffPolicy)

        val goalPeriodic =
            com.example.notification.GoalThresholdNotificationManager.buildPeriodicWorkRequest()
        assertTrue(goalPeriodic.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(goalPeriodic.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, goalPeriodic.workSpec.backoffPolicy)

        val goalImmediate =
            com.example.notification.GoalThresholdNotificationManager.buildImmediateWorkRequest()
        assertTrue(goalImmediate.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(goalImmediate.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, goalImmediate.workSpec.backoffPolicy)

        val widgetSync =
            com.example.widget.TarazinoQuickLogWidgetProvider.buildWidgetSyncWorkRequest(
                action = com.example.widget.TarazinoQuickLogWidgetProvider.ACTION_QUICK_PAY_NEXT_INSTALLMENT,
                installmentId = 42L
            )
        assertTrue(widgetSync.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(widgetSync.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, widgetSync.workSpec.backoffPolicy)

        val cloudOneTime =
            com.example.work.CloudBackupWorkScheduler.buildOneTimeWorkRequest(wifiOnly = false)
        assertTrue(cloudOneTime.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(cloudOneTime.workSpec.constraints.requiresStorageNotLow())
        assertEquals(
            androidx.work.NetworkType.CONNECTED,
            cloudOneTime.workSpec.constraints.requiredNetworkType
        )
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, cloudOneTime.workSpec.backoffPolicy)

        val cloudPeriodicWifi =
            com.example.work.CloudBackupWorkScheduler.buildPeriodicWorkRequest(wifiOnly = true)
        assertTrue(cloudPeriodicWifi.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(cloudPeriodicWifi.workSpec.constraints.requiresStorageNotLow())
        assertEquals(
            androidx.work.NetworkType.UNMETERED,
            cloudPeriodicWifi.workSpec.constraints.requiredNetworkType
        )
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, cloudPeriodicWifi.workSpec.backoffPolicy)
    }

    @Test
    fun verifyMemoryMonitorHeapLoggingAndChannelTrimming() {
        val mb = 1024L * 1024L
        var simulatedNow = 10_000L
        var simulatedUsedMb = 40L
        var simulatedLowMem = false
        val loggedRecords = mutableListOf<Triple<com.example.core.HeapPressureLevel, String, String>>()

        val engine = com.example.core.MemoryMonitorEngine(
            metricsProvider = com.example.core.HeapMetricsProvider {
                com.example.core.RawHeapMetrics(
                    timestampMs = simulatedNow,
                    totalMemoryBytes = 100L * mb,
                    freeMemoryBytes = (100L - simulatedUsedMb) * mb,
                    maxMemoryBytes = 100L * mb,
                    nativeHeapAllocatedBytes = 12L * mb,
                    systemAvailableRamBytes = 512L * mb,
                    systemTotalRamBytes = 2048L * mb,
                    systemLowMemory = simulatedLowMem
                )
            },
            logger = object : com.example.core.MemoryLogger {
                override fun log(level: com.example.core.HeapPressureLevel, tag: String, message: String) {
                    loggedRecords.add(Triple(level, tag, message))
                }
            },
            maxHistorySize = 4
        )

        var trimCallbackCount = 0
        val animController = com.example.ui.animation.AnimationController()
        animController.acquireNavigationChannel(com.example.ui.animation.AnimationController.CHANNEL_MAIN_TAB_NAV)
        animController.acquireFloatChannel("ephemeral_card_1", initialValue = 1f)
        animController.acquireFloatChannel("ephemeral_card_2", initialValue = 1f)
        assertEquals(3, animController.pooledChannelCount())

        engine.registerTrimListener { _, _ ->
            trimCallbackCount++
            animController.trimIdleChannels()
        }

        // 1. Optimal sample (40%)
        val s1 = engine.sampleAndLog("unit_optimal")
        assertEquals(40, s1.usagePercent)
        assertEquals(com.example.core.HeapPressureLevel.OPTIMAL, s1.pressureLevel)
        assertTrue(s1.formatLogLine().contains("reason=unit_optimal"))
        assertTrue(s1.formatLogLine().contains("40%"))
        assertEquals(0, trimCallbackCount)

        // 2. Throttled sample within 5s should be skipped
        simulatedNow += 1_000L
        assertEquals(null, engine.sampleIfStale("too_soon", minIntervalMs = 5_000L))

        // 3. Elevated sample (70%) after interval
        simulatedNow += 6_000L
        simulatedUsedMb = 70L
        val s2 = engine.sampleIfStale("unit_elevated", minIntervalMs = 5_000L)
        assertTrue(s2 != null)
        assertEquals(70, s2!!.usagePercent)
        assertEquals(com.example.core.HeapPressureLevel.ELEVATED, s2.pressureLevel)
        assertEquals(0, trimCallbackCount)

        // 4. Critical sample (85%) triggers trim listener & releases idle non-core animation channels
        simulatedNow += 6_000L
        simulatedUsedMb = 85L
        val s3 = engine.sampleAndLog("unit_critical")
        assertEquals(85, s3.usagePercent)
        assertEquals(com.example.core.HeapPressureLevel.CRITICAL, s3.pressureLevel)
        assertEquals(1, trimCallbackCount)
        assertEquals(1, animController.pooledChannelCount())

        // 5. System onTrimMemory + bounded history eviction (maxHistorySize = 4)
        simulatedNow += 6_000L
        simulatedUsedMb = 50L
        engine.onSystemTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        simulatedNow += 6_000L
        engine.sampleAndLog("unit_post_trim")

        val finalState = engine.state.value
        assertEquals(5, finalState.sampleCount)
        assertEquals(1, finalState.trimEventCount)
        assertEquals(85, finalState.peakUsagePercent)
        assertEquals(4, finalState.recentHistory.size)
        assertEquals(5, loggedRecords.size)
        assertEquals(com.example.core.MemoryMonitorEngine.DEFAULT_LOG_TAG, loggedRecords.first().second)
    }

    @Test
    fun verifySampleDataGateStrictlyDebugOnly() {
        // Release build type must NEVER allow sample data regardless of any flag
        assertTrue(!com.example.data.TarazinoDatabase.shouldSeedSampleData(isDebugBuild = false, enableSampleDataFlag = false))
        assertTrue(!com.example.data.TarazinoDatabase.shouldSeedSampleData(isDebugBuild = false, enableSampleDataFlag = true))
        // Debug build type requires ENABLE_SAMPLE_DATA = true
        assertTrue(!com.example.data.TarazinoDatabase.shouldSeedSampleData(isDebugBuild = true, enableSampleDataFlag = false))
        assertTrue(com.example.data.TarazinoDatabase.shouldSeedSampleData(isDebugBuild = true, enableSampleDataFlag = true))
        // Debug unit test variant itself runs with debug BuildConfig
        assertEquals(com.example.BuildConfig.DEBUG, com.example.BuildConfig.ENABLE_SAMPLE_DATA)

        // Defense-in-depth: SeedDataEngine refuses execution immediately when allowSampleSeed = false
        val throwingDao = java.lang.reflect.Proxy.newProxyInstance(
            com.example.data.TarazinoDao::class.java.classLoader,
            arrayOf(com.example.data.TarazinoDao::class.java)
        ) { _, method, _ ->
            throw AssertionError("Release seed guard failed; DAO method invoked: ${method.name}")
        } as com.example.data.TarazinoDao

        val seededInRelease = kotlinx.coroutines.runBlocking {
            com.example.data.SeedDataEngine.populateRealisticIranianSeedData(
                dao = throwingDao,
                allowSampleSeed = false
            )
        }
        assertTrue(!seededInRelease)
    }

    @Test
    fun verifyEntryLevelFrameAndMemoryPerformanceBudgets() {
        val mb = 1024L * 1024L
        val healthySnapshot = com.example.core.HeapSnapshot(
            timestampMs = 1_000L,
            reason = "benchmark_check",
            usedHeapBytes = 52L * mb,
            allocatedHeapBytes = 80L * mb,
            maxHeapBytes = 192L * mb,
            freeHeapBytes = 140L * mb,
            nativeHeapAllocatedBytes = 18L * mb,
            usagePercent = 27,
            pressureLevel = com.example.core.HeapPressureLevel.OPTIMAL
        )
        val passingEval = com.example.core.MemoryMonitor.evaluateEntryLevelBudget(
            p95FrameDurationCpuMs = 11.4,
            p99FrameOverrunMs = 1.2,
            snapshot = healthySnapshot
        )
        assertTrue(passingEval.withinAllBudgets)

        val jankyEval = com.example.core.MemoryMonitor.evaluateEntryLevelBudget(
            p95FrameDurationCpuMs = 24.5,
            p99FrameOverrunMs = 14.0,
            snapshot = healthySnapshot
        )
        assertTrue(!jankyEval.withinAllBudgets)
        assertTrue(!jankyEval.frameCpuWithinLimit)
        assertTrue(!jankyEval.frameOverrunWithinLimit)

        val highMemSnapshot = healthySnapshot.copy(
            usedHeapBytes = 160L * mb,
            usagePercent = 84,
            pressureLevel = com.example.core.HeapPressureLevel.CRITICAL
        )
        val highMemEval = com.example.core.MemoryMonitor.evaluateEntryLevelBudget(
            p95FrameDurationCpuMs = 10.0,
            p99FrameOverrunMs = 0.0,
            snapshot = highMemSnapshot
        )
        assertTrue(!highMemEval.withinAllBudgets)
        assertTrue(!highMemEval.heapMbWithinLimit)
        assertTrue(!highMemEval.heapPercentWithinLimit)
    }

    @Test
    fun verifyAnimationControllerStandardizedSpringPhysicsAccess() {
        val controller = com.example.ui.animation.AnimationController()
        val expectedStiffness = androidx.compose.animation.core.Spring.StiffnessLow
        val expectedDamping = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy

        assertEquals(expectedStiffness, com.example.ui.animation.AnimationController.DEFAULT_STIFFNESS, 0.0001f)
        assertEquals(expectedDamping, com.example.ui.animation.AnimationController.DEFAULT_DAMPING_RATIO, 0.0001f)
        assertEquals(expectedStiffness, controller.stiffness, 0.0001f)
        assertEquals(expectedDamping, controller.dampingRatio, 0.0001f)

        val typedSpecs = listOf(
            controller.floatSpringSpec,
            controller.pressScaleSpringSpec,
            controller.themeMorphSpringSpec,
            controller.angularSpringSpec,
            controller.colorSpringSpec,
            controller.intOffsetSpringSpec,
            controller.intSizeSpringSpec,
            controller.dpSpringSpec,
            controller.offsetSpringSpec,
            controller.rectSpringSpec
        )
        typedSpecs.forEach { spec ->
            assertEquals(expectedStiffness, spec.stiffness, 0.0001f)
            assertEquals(expectedDamping, spec.dampingRatio, 0.0001f)
        }

        val customThresholdFloat = controller.springSpec(visibilityThreshold = 0.02f)
        assertEquals(expectedStiffness, customThresholdFloat.stiffness, 0.0001f)
        assertEquals(expectedDamping, customThresholdFloat.dampingRatio, 0.0001f)
        assertEquals(0.02f, customThresholdFloat.visibilityThreshold ?: 0f, 0.0001f)

        val staticFactorySpec = com.example.ui.animation.AnimationController.standardSpring<Float>(visibilityThreshold = 0.1f)
        assertEquals(expectedStiffness, staticFactorySpec.stiffness, 0.0001f)
        assertEquals(expectedDamping, staticFactorySpec.dampingRatio, 0.0001f)
        assertEquals(0.1f, staticFactorySpec.visibilityThreshold ?: 0f, 0.0001f)

        // Single source of truth: TarazinoMotionSpecs delegates identically to AnimationController
        assertTrue(com.example.ui.components.TarazinoMotionSpecs.fluidBouncySpring() === controller.floatSpringSpec)
        assertTrue(com.example.ui.components.TarazinoMotionSpecs.pressScaleSpring() === controller.pressScaleSpringSpec)
        assertTrue(com.example.ui.components.TarazinoMotionSpecs.cardFlipSpring() === controller.angularSpringSpec)
        assertTrue(com.example.ui.components.TarazinoMotionSpecs.colorMorphSpring() === controller.colorSpringSpec)
        assertTrue(com.example.ui.components.TarazinoMotionSpecs.dpSpring() === controller.dpSpringSpec)

        val floatAnim = controller.createFloatAnimatable(initialValue = 0.5f)
        assertEquals(0.5f, floatAnim.value, 0.0001f)
    }

    @Test
    fun verifyPersianMonthlyEventsCalendarEngineAndLeapYears() {
        val sampleEvents = listOf(
            com.example.data.EventEntity(
                id = 1L,
                title = "قسط سوم وام بانک مهر",
                eventType = com.example.data.EventType.LOAN_DUE_DATE.name,
                dateJalali = "1405/08/15",
                amountToman = 6_500_000L,
                isCompleted = false,
                installmentId = 101L,
                counterpartyName = "بانک مهر ایران"
            ),
            com.example.data.EventEntity(
                id = 2L,
                title = "نقطه عطف تسویه ۵۰٪ وام",
                eventType = com.example.data.EventType.PAYMENT_MILESTONE.name,
                dateJalali = "1405/08/15",
                amountToman = 12_000_000L,
                isCompleted = true,
                counterpartyName = "بانک مهر ایران"
            ),
            com.example.data.EventEntity(
                id = 3L,
                title = "رویداد ماه دیگر",
                eventType = com.example.data.EventType.REMINDER.name,
                dateJalali = "1405/09/05",
                amountToman = 0L,
                isCompleted = false
            )
        )
        // Installment 101 is already linked via EventEntity(id=1, installmentId=101) and must NOT be duplicated.
        // Installment 102 is unlinked and should be projected cleanly onto day 24.
        val sampleInstallments = listOf(
            com.example.data.InstallmentEntity(
                id = 101L,
                obligationId = 10L,
                installmentNumber = 3,
                title = "قسط سوم وام بانک مهر",
                dueDateJalali = "1405/08/15",
                amountToman = 6_500_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            com.example.data.InstallmentEntity(
                id = 102L,
                obligationId = 10L,
                installmentNumber = 4,
                title = "قسط چهارم اسنپ‌پی",
                dueDateJalali = "1405/08/24",
                amountToman = 2_500_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            )
        )

        val abanModel = com.example.domain.PersianMonthlyEventsEngine.buildMonthModel(
            year = 1405,
            month = 8,
            events = sampleEvents,
            installments = sampleInstallments,
            todayJalali = "1405/08/20"
        )
        assertEquals(30, abanModel.daysInMonth)
        assertEquals("پاییز", abanModel.seasonNameFa)
        assertEquals(3, abanModel.allMonthEvents.size)
        assertEquals(2, abanModel.loanDueCount)
        assertEquals(1, abanModel.milestoneCount)
        assertEquals(1, abanModel.completedCount)
        assertEquals(21_000_000L, abanModel.totalMonthAmountToman)

        val day15 = abanModel.cells[14]
        assertEquals(15, day15.dayOfMonth)
        assertEquals(2, day15.totalEvents)
        assertTrue(day15.hasOverdueEvent)

        val milestoneOnly = com.example.domain.PersianMonthlyEventsEngine.buildMonthModel(
            year = 1405,
            month = 8,
            events = sampleEvents,
            installments = sampleInstallments,
            filter = com.example.domain.MonthlyEventFilter.PAYMENT_MILESTONE,
            todayJalali = "1405/08/20"
        )
        assertEquals(1, milestoneOnly.allMonthEvents.size)
        assertEquals(com.example.data.EventType.PAYMENT_MILESTONE, milestoneOnly.allMonthEvents.first().eventType)

        // Verify Persian leap-year vs common-year Esfand month lengths
        val leapEsfand1403 = com.example.domain.PersianMonthlyEventsEngine.buildMonthModel(
            year = 1403,
            month = 12,
            events = emptyList(),
            todayJalali = "1403/12/10"
        )
        assertEquals(30, leapEsfand1403.daysInMonth)
        assertTrue(leapEsfand1403.isLeapYear)

        val commonEsfand1405 = com.example.domain.PersianMonthlyEventsEngine.buildMonthModel(
            year = 1405,
            month = 12,
            events = emptyList(),
            todayJalali = "1405/12/10"
        )
        assertEquals(29, commonEsfand1405.daysInMonth)
        assertTrue(!commonEsfand1405.isLeapYear)
    }

    @Test
    fun verifyLoanRepaymentCalculatorEngineMathAndValidation() {
        // 1. Standard amortized loan: 100,000,000 Toman at 18% annual over 24 months
        // Exact formula: r = 0.015, M = 100M * [0.015*(1.015)^24] / [(1.015)^24 - 1] = 4,992,410 Toman
        val standard = com.example.domain.LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 100_000_000L,
            annualInterestRatePercent = 18.0,
            durationValue = 24,
            durationUnit = com.example.domain.LoanDurationUnit.MONTHS,
            startDateJalali = "1405/08/01"
        )
        assertTrue(standard.isValid)
        assertEquals(24, standard.totalMonths)
        assertEquals(4_992_410L, standard.monthlyRepaymentToman)
        assertEquals(24, standard.schedule.size)
        assertEquals(0L, standard.schedule.last().remainingBalanceToman)
        assertEquals("1407/08/01", standard.estimatedPayoffDateJalali)
        assertTrue(standard.totalInterestToman > 19_000_000L)
        assertEquals(standard.principalAmountToman + standard.totalInterestToman, standard.totalRepaymentToman)

        // 2. Zero-interest loan (0% Qarz-al-Hasanah): 24,000,000 Toman over 2 years (24 months)
        val zeroInterest = com.example.domain.LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 24_000_000L,
            annualInterestRatePercent = 0.0,
            durationValue = 2,
            durationUnit = com.example.domain.LoanDurationUnit.YEARS,
            startDateJalali = "1405/01/15"
        )
        assertTrue(zeroInterest.isValid)
        assertEquals(24, zeroInterest.totalMonths)
        assertEquals(1_000_000L, zeroInterest.monthlyRepaymentToman)
        assertEquals(0L, zeroInterest.totalInterestToman)
        assertEquals(24_000_000L, zeroInterest.totalRepaymentToman)
        assertEquals(1f, zeroInterest.principalShareRatio, 0.0001f)

        // 3. Invalid inputs rejected cleanly
        val invalidPrincipal = com.example.domain.LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 0L,
            annualInterestRatePercent = 18.0,
            durationValue = 12
        )
        assertTrue(!invalidPrincipal.isValid)

        val invalidDuration = com.example.domain.LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 50_000_000L,
            annualInterestRatePercent = 18.0,
            durationValue = 0
        )
        assertTrue(!invalidDuration.isValid)

        val invalidRate = com.example.domain.LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 50_000_000L,
            annualInterestRatePercent = -2.0,
            durationValue = 12
        )
        assertTrue(!invalidRate.isValid)
    }

    @Test
    fun verifyMonthlyExpenseTrendEngineFromRoomMilestones() {
        val aggregates = listOf(
            com.example.data.MonthlyMilestoneExpenseAggregate(
                yearMonth = "1405/06",
                totalAmountToman = 10_000_000L,
                completedAmountToman = 10_000_000L,
                pendingAmountToman = 0L,
                milestoneAmountToman = 4_000_000L,
                loanDueAmountToman = 6_000_000L,
                checkAmountToman = 0L,
                totalEventCount = 2,
                milestoneCount = 1,
                completedCount = 2
            ),
            com.example.data.MonthlyMilestoneExpenseAggregate(
                yearMonth = "1405/07",
                totalAmountToman = 15_000_000L,
                completedAmountToman = 15_000_000L,
                pendingAmountToman = 0L,
                milestoneAmountToman = 5_000_000L,
                loanDueAmountToman = 10_000_000L,
                checkAmountToman = 0L,
                totalEventCount = 3,
                milestoneCount = 1,
                completedCount = 3
            ),
            com.example.data.MonthlyMilestoneExpenseAggregate(
                yearMonth = "1405/08",
                totalAmountToman = 25_000_000L,
                completedAmountToman = 5_000_000L,
                pendingAmountToman = 20_000_000L,
                milestoneAmountToman = 12_000_000L,
                loanDueAmountToman = 8_000_000L,
                checkAmountToman = 5_000_000L,
                totalEventCount = 4,
                milestoneCount = 2,
                completedCount = 1
            ),
            com.example.data.MonthlyMilestoneExpenseAggregate(
                yearMonth = "1405/09",
                totalAmountToman = 30_000_000L,
                completedAmountToman = 0L,
                pendingAmountToman = 30_000_000L,
                milestoneAmountToman = 20_000_000L,
                loanDueAmountToman = 10_000_000L,
                checkAmountToman = 0L,
                totalEventCount = 3,
                milestoneCount = 1,
                completedCount = 0
            )
        )

        val report6m = com.example.domain.MonthlyExpenseTrendEngine.buildReport(
            aggregates = aggregates,
            horizonMonths = 6,
            filter = com.example.domain.ExpenseTrendSeriesFilter.ALL_EVENTS,
            todayJalali = "1405/08/15"
        )
        assertTrue(report6m.hasAnyData)
        assertEquals(6, report6m.points.size)
        assertEquals(80_000_000L, report6m.totalWindowExpenseToman)
        assertEquals(20_000_000L, report6m.averageMonthlyExpenseToman)
        assertEquals(30_000_000L, report6m.maxPointAmountToman)
        assertEquals("1405/09", report6m.peakMonth?.yearMonthKey)
        assertEquals(25_000_000L, report6m.currentMonthAmountToman)
        assertEquals(30_000_000L, report6m.totalCompletedToman)
        assertEquals(50_000_000L, report6m.totalPendingToman)
        assertEquals(38, report6m.completionRatePercent)
        // Month 1405/07 (+50% over 1405/06)
        assertEquals(50, report6m.points[1].monthOverMonthDeltaPercent)
        assertTrue(report6m.points[2].isCurrentMonth)

        // Milestones-only filter
        val milestoneOnly = com.example.domain.MonthlyExpenseTrendEngine.buildReport(
            aggregates = aggregates,
            horizonMonths = 6,
            filter = com.example.domain.ExpenseTrendSeriesFilter.PAYMENT_MILESTONES,
            todayJalali = "1405/08/15"
        )
        assertEquals(41_000_000L, milestoneOnly.totalWindowExpenseToman)
        assertEquals(20_000_000L, milestoneOnly.maxPointAmountToman)

        // 12-month horizon
        val report12m = com.example.domain.MonthlyExpenseTrendEngine.buildReport(
            aggregates = aggregates,
            horizonMonths = 12,
            filter = com.example.domain.ExpenseTrendSeriesFilter.LOAN_AND_CHECKS,
            todayJalali = "1405/08/15"
        )
        assertEquals(12, report12m.points.size)
        assertEquals(39_000_000L, report12m.totalWindowExpenseToman)

        // Empty Room database produces clean empty report
        val emptyReport = com.example.domain.MonthlyExpenseTrendEngine.buildReport(
            aggregates = emptyList(),
            horizonMonths = 6,
            todayJalali = "1405/08/15"
        )
        assertTrue(!emptyReport.hasAnyData)
        assertEquals(0L, emptyReport.totalWindowExpenseToman)
        assertEquals(com.example.domain.ExpenseTrendDirection.STABLE, emptyReport.trendDirection)
    }

    @Test
    fun verifyMonthlyBudgetTrackerEngineCalculationsAndValidation() {
        val sampleCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 1L,
                name = "مسکن و اجاره",
                iconKey = com.example.data.BudgetCategoryIconKey.HOUSING.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = 12_000_000L // 120% -> OVER_BUDGET
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 5_000_000L,
                actualSpentToman = 4_250_000L // 85% -> WARNING
            ),
            com.example.data.BudgetCategoryEntity(
                id = 3L,
                name = "قبوض و اینترنت",
                iconKey = com.example.data.BudgetCategoryIconKey.UTILITIES.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 5_000_000L,
                actualSpentToman = 2_000_000L // 40% -> HEALTHY
            ),
            com.example.data.BudgetCategoryEntity(
                id = 4L,
                name = "ماه دیگر",
                iconKey = com.example.data.BudgetCategoryIconKey.OTHER.name,
                yearMonthJalali = "1405/09",
                monthlyLimitToman = 4_000_000L,
                actualSpentToman = 1_000_000L
            )
        )

        val report = com.example.domain.MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = 1405,
            month = 8,
            categories = sampleCategories
        )
        assertEquals(3, report.allItems.size)
        assertEquals(20_000_000L, report.totalLimitToman)
        assertEquals(18_250_000L, report.totalSpentToman)
        assertEquals(1_750_000L, report.totalRemainingToman)
        assertEquals(0L, report.totalOverspentToman)
        assertEquals(91, report.overallUtilizationPercent)
        assertEquals(com.example.domain.BudgetCategoryStatus.WARNING, report.overallStatus)
        assertEquals(1, report.overBudgetCount)
        assertEquals(1, report.warningCount)
        assertEquals(1, report.healthyCount)

        // First sorted item should be the over-budget category
        val firstItem = report.allItems.first()
        assertEquals(com.example.domain.BudgetCategoryStatus.OVER_BUDGET, firstItem.status)
        assertEquals(120, firstItem.utilizationPercent)
        assertEquals(2_000_000L, firstItem.overspentToman)
        assertEquals(1f, firstItem.progressBarFraction, 0.0001f)

        // Filter OVER_BUDGET
        val overOnly = com.example.domain.MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = 1405,
            month = 8,
            categories = sampleCategories,
            filter = com.example.domain.BudgetCategoryFilter.OVER_BUDGET
        )
        assertEquals(1, overOnly.filteredItems.size)
        assertEquals(1L, overOnly.filteredItems.first().entity.id)

        // Input validation checks
        assertTrue(!com.example.domain.MonthlyBudgetTrackerEngine.validateCategoryInput("", 5_000_000L, 0L).isValid)
        assertTrue(!com.example.domain.MonthlyBudgetTrackerEngine.validateCategoryInput("خوراک", 0L, 0L).isValid)
        assertTrue(!com.example.domain.MonthlyBudgetTrackerEngine.validateCategoryInput("خوراک", 5_000_000L, -100L).isValid)
        assertTrue(com.example.domain.MonthlyBudgetTrackerEngine.validateCategoryInput("خوراک", 5_000_000L, 1_500_000L).isValid)
    }

    @Test
    fun verifyCustomSavingsGoalsEngineWithBudgetIntegration() {
        val budgetCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 10L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = 6_000_000L // 4,000,000 remaining
            ),
            com.example.data.BudgetCategoryEntity(
                id = 11L,
                name = "تفریح و خرید",
                iconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 5_000_000L,
                actualSpentToman = 3_000_000L // 2,000,000 remaining
            )
        )
        val budgetReport = com.example.domain.MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = 1405,
            month = 8,
            categories = budgetCategories
        )
        // Total budget limit = 15M, spent = 9M, surplus = 6M

        val goals = listOf(
            com.example.data.SavingsGoalEntity(
                id = 1L,
                title = "صندوق اضطراری",
                category = com.example.data.SavingsGoalCategory.EMERGENCY_FUND.name,
                targetAmountToman = 50_000_000L,
                savedAmountToman = 20_000_000L, // 40%, remaining 30M
                monthlyContributionTargetToman = 5_000_000L, // 6 months to target
                linkedBudgetCategoryId = 10L
            ),
            com.example.data.SavingsGoalEntity(
                id = 2L,
                title = "سفر نوروزی",
                category = com.example.data.SavingsGoalCategory.TRAVEL.name,
                targetAmountToman = 10_000_000L,
                savedAmountToman = 10_000_000L, // 100% achieved
                monthlyContributionTargetToman = 2_000_000L,
                linkedBudgetCategoryId = 11L
            )
        )

        // 1. Fully covered portfolio (budget surplus 6M + free cashflow (30M - 5M debt - 15M budget = 10M) = 16M >= 5M active planned)
        val covered = com.example.domain.CustomSavingsGoalsEngine.evaluatePortfolio(
            goals = goals,
            budgetReport = budgetReport,
            budgetCategories = budgetCategories,
            monthlyIncomeToman = 30_000_000L,
            currentMonthDebtDueToman = 5_000_000L,
            todayJalali = "1405/08/10"
        )
        assertEquals(60_000_000L, covered.totalTargetToman)
        assertEquals(30_000_000L, covered.totalSavedToman)
        assertEquals(30_000_000L, covered.totalRemainingToTargetToman)
        assertEquals(50, covered.overallProgressPercent)
        assertEquals(1, covered.achievedCount)
        assertEquals(1, covered.activeCount)
        assertEquals(5_000_000L, covered.totalMonthlyContributionTargetToman)
        assertEquals(6_000_000L, covered.availableBudgetSurplusToman)
        assertEquals(10_000_000L, covered.estimatedFreeCashflowToman)
        assertEquals(16_000_000L, covered.effectiveMonthlySavingsCapacityToman)
        assertEquals(com.example.domain.SavingsBudgetAlignmentStatus.FULLY_COVERED, covered.budgetAlignmentStatus)
        assertEquals(100, covered.budgetCoveragePercent)

        // Active goal is sorted before achieved goal
        val emergencyProgress = covered.goals.first()
        assertEquals(1L, emergencyProgress.entity.id)
        assertEquals(40, emergencyProgress.progressPercent)
        assertEquals(6, emergencyProgress.estimatedMonthsToTarget)
        assertEquals("خوراک و سوپرمارکت", emergencyProgress.linkedBudgetCategoryName)
        assertEquals(4_000_000L, emergencyProgress.linkedBudgetRemainingToman)
        assertTrue(emergencyProgress.projectedCompletionMonthFa != null)

        val travelProgress = covered.goals[1]
        assertTrue(travelProgress.isAchieved)
        assertEquals(0, travelProgress.estimatedMonthsToTarget)

        // 2. Partial coverage when planned monthly exceeds budget surplus with zero free cashflow
        val partialGoals = listOf(
            goals.first().copy(monthlyContributionTargetToman = 12_000_000L)
        )
        val partial = com.example.domain.CustomSavingsGoalsEngine.evaluatePortfolio(
            goals = partialGoals,
            budgetReport = budgetReport,
            budgetCategories = budgetCategories,
            monthlyIncomeToman = 0L,
            currentMonthDebtDueToman = 0L,
            todayJalali = "1405/08/10"
        )
        assertEquals(com.example.domain.SavingsBudgetAlignmentStatus.PARTIAL_COVERAGE, partial.budgetAlignmentStatus)
        assertEquals(50, partial.budgetCoveragePercent)

        // 3. Over-allocated when no budget surplus or free cashflow exists
        val overAllocated = com.example.domain.CustomSavingsGoalsEngine.evaluatePortfolio(
            goals = partialGoals,
            budgetReport = null,
            budgetCategories = emptyList(),
            monthlyIncomeToman = 0L,
            currentMonthDebtDueToman = 0L,
            todayJalali = "1405/08/10"
        )
        assertEquals(com.example.domain.SavingsBudgetAlignmentStatus.OVER_ALLOCATED, overAllocated.budgetAlignmentStatus)
        assertEquals(0, overAllocated.budgetCoveragePercent)

        // 4. Input validation
        assertTrue(!com.example.domain.CustomSavingsGoalsEngine.validateSavingsGoalInput("", 10_000_000L, 0L, 1_000_000L).isValid)
        assertTrue(!com.example.domain.CustomSavingsGoalsEngine.validateSavingsGoalInput("هدف", 0L, 0L, 1_000_000L).isValid)
        assertTrue(!com.example.domain.CustomSavingsGoalsEngine.validateSavingsGoalInput("هدف", 10_000_000L, -500L, 1_000_000L).isValid)
        assertTrue(!com.example.domain.CustomSavingsGoalsEngine.validateSavingsGoalInput("هدف", 10_000_000L, 0L, -100L).isValid)
        assertTrue(com.example.domain.CustomSavingsGoalsEngine.validateSavingsGoalInput("هدف خرید خودرو", 250_000_000L, 25_000_000L, 10_000_000L).isValid)
    }

    @Test
    fun verifyDebtStrategyCalculatorEngineSnowballVsAvalanche() {
        val debts = listOf(
            com.example.domain.CalculatorDebtItem(
                id = "high_apr",
                name = "کارت اعتباری پرهزینه",
                balanceToman = 40_000_000L,
                annualInterestRatePercent = 30.0,
                minimumPaymentToman = 2_000_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "small_low_apr",
                name = "خرید اقساطی کوچک",
                balanceToman = 10_000_000L,
                annualInterestRatePercent = 6.0,
                minimumPaymentToman = 1_000_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "mid_apr",
                name = "وام بانکی",
                balanceToman = 25_000_000L,
                annualInterestRatePercent = 18.0,
                minimumPaymentToman = 1_500_000L
            )
        )

        // 1. Verify sorting by interest rate and by balance
        val byRateDesc = com.example.domain.DebtStrategyCalculatorEngine.sortDebts(
            debts,
            com.example.domain.DebtSortCriterion.INTEREST_RATE_DESC
        )
        assertEquals(listOf("high_apr", "mid_apr", "small_low_apr"), byRateDesc.map { it.id })

        val byBalanceAsc = com.example.domain.DebtStrategyCalculatorEngine.sortDebts(
            debts,
            com.example.domain.DebtSortCriterion.BALANCE_ASC
        )
        assertEquals(listOf("small_low_apr", "mid_apr", "high_apr"), byBalanceAsc.map { it.id })

        val byBalanceDesc = com.example.domain.DebtStrategyCalculatorEngine.sortDebts(
            debts,
            com.example.domain.DebtSortCriterion.BALANCE_DESC
        )
        assertEquals(listOf("high_apr", "mid_apr", "small_low_apr"), byBalanceDesc.map { it.id })

        // 2. Compare Avalanche vs Snowball vs Minimum-Only with 3M extra monthly payment
        val report = com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
            debts = debts,
            extraMonthlyPaymentToman = 3_000_000L,
            startDateJalali = "1405/08/01"
        )
        assertEquals(3, report.debtsCount)
        assertEquals(75_000_000L, report.totalStartingBalanceToman)
        assertEquals(4_500_000L, report.totalMinimumPaymentToman)
        assertEquals(7_500_000L, report.totalMonthlyPaymentToman)

        // Both strategies must clear faster and pay strictly less interest than minimum-only baseline
        assertTrue(report.avalanche.monthsToDebtFree < report.minimumOnlyMonths)
        assertTrue(report.snowball.monthsToDebtFree < report.minimumOnlyMonths)
        assertTrue(report.avalanche.interestSavedVsMinimumOnlyToman > 0L)
        assertTrue(report.snowball.interestSavedVsMinimumOnlyToman > 0L)
        assertTrue(report.avalanche.monthsSavedVsMinimumOnly > 0)

        // Avalanche prioritizes 30% debt first and must pay strictly less total interest than Snowball
        assertTrue(report.avalanche.totalInterestPaidToman < report.snowball.totalInterestPaidToman)
        assertTrue(report.avalancheInterestAdvantageOverSnowballToman > 0L)
        assertEquals(com.example.domain.DebtPayoffStrategy.AVALANCHE, report.recommendedStrategy)

        // Snowball clears the smallest debt first in milestone order
        assertEquals("small_low_apr", report.snowball.milestones.first().debt.id)
        // Curves start at full balance and end at 0 balance
        assertEquals(75_000_000L, report.avalanche.monthlyCurve.first().remainingBalanceToman)
        assertEquals(0L, report.avalanche.monthlyCurve.last().remainingBalanceToman)
        assertEquals(0L, report.snowball.monthlyCurve.last().remainingBalanceToman)
        assertTrue(report.avalanche.debtFreeDateJalali.startsWith("14"))

        // 3. Input validation (including rejecting minimum payment below monthly interest)
        assertTrue(!com.example.domain.DebtStrategyCalculatorEngine.validateDebtInput("", 10_000_000L, 18.0, 1_000_000L).isValid)
        assertTrue(!com.example.domain.DebtStrategyCalculatorEngine.validateDebtInput("وام", 0L, 18.0, 1_000_000L).isValid)
        assertTrue(!com.example.domain.DebtStrategyCalculatorEngine.validateDebtInput("وام", 100_000_000L, 24.0, 1_500_000L).isValid) // monthly interest is 2M > 1.5M
        assertTrue(com.example.domain.DebtStrategyCalculatorEngine.validateDebtInput("وام", 100_000_000L, 24.0, 3_500_000L).isValid)
    }

    @Test
    fun verifyMonthlyFinancialPdfReportEnginePayloadAndCaption() {
        val counterparties = listOf(
            com.example.data.CounterpartyEntity(
                id = 1L,
                name = "بانک مهر ایران",
                category = com.example.data.EntityCategory.BANK.name
            )
        )
        val obligations = listOf(
            com.example.data.ObligationEntity(
                id = 10L,
                counterpartyId = 1L,
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                title = "وام قرض‌الحسنه بانک مهر",
                principalAmountToman = 30_000_000L,
                installmentCount = 3,
                firstDueDateJalali = "1405/07/10"
            ),
            // Receivables must be excluded from active debts
            com.example.data.ObligationEntity(
                id = 11L,
                counterpartyId = 1L,
                category = com.example.data.ObligationCategory.PERSONAL_RECEIVABLE.name,
                title = "طلب شخصی",
                principalAmountToman = 5_000_000L,
                installmentCount = 1,
                firstDueDateJalali = "1405/08/10"
            )
        )
        val installments = listOf(
            com.example.data.InstallmentEntity(
                id = 100L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط ۱ وام بانک مهر",
                dueDateJalali = "1405/07/10",
                amountToman = 10_000_000L,
                paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            com.example.data.InstallmentEntity(
                id = 101L,
                obligationId = 10L,
                installmentNumber = 2,
                title = "قسط ۲ وام بانک مهر",
                dueDateJalali = "1405/08/10",
                amountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            com.example.data.InstallmentEntity(
                id = 102L,
                obligationId = 10L,
                installmentNumber = 3,
                title = "قسط ۳ وام بانک مهر",
                dueDateJalali = "1405/08/25",
                amountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            )
        )
        val savingsGoals = listOf(
            com.example.data.SavingsGoalEntity(
                id = 1L,
                title = "صندوق اضطراری",
                category = com.example.data.SavingsGoalCategory.EMERGENCY_FUND.name,
                targetAmountToman = 40_000_000L,
                savedAmountToman = 20_000_000L,
                monthlyContributionTargetToman = 4_000_000L
            )
        )
        val budgets = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 1L,
                name = "خوراک",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 12_000_000L,
                actualSpentToman = 7_000_000L
            )
        )
        val events = listOf(
            // Linked to installment 101 -> must NOT be duplicated with unlinked installment 101
            com.example.data.EventEntity(
                id = 1L,
                title = "قسط ۲ وام بانک مهر (معوق)",
                eventType = com.example.data.EventType.LOAN_DUE_DATE.name,
                dateJalali = "1405/08/10",
                amountToman = 10_000_000L,
                isCompleted = false,
                installmentId = 101L,
                counterpartyName = "بانک مهر ایران"
            ),
            com.example.data.EventEntity(
                id = 2L,
                title = "نقطه عطف تسویه ۶۶٪ وام",
                eventType = com.example.data.EventType.PAYMENT_MILESTONE.name,
                dateJalali = "1405/08/28",
                amountToman = 5_000_000L,
                isCompleted = false,
                counterpartyName = "بانک مهر ایران"
            )
        )

        val payload = com.example.export.MonthlyFinancialPdfReportEngine.buildMonthlyReportPayload(
            year = 1405,
            month = 8,
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            savingsGoals = savingsGoals,
            budgetCategories = budgets,
            events = events,
            currencyUnit = CurrencyUnit.TOMAN,
            todayJalali = "1405/08/15"
        )

        // Active debts: only obligation 10 (receivable 11 excluded)
        assertEquals(1, payload.activeDebtsCount)
        assertEquals(20_000_000L, payload.totalActiveDebtRemainingToman)
        assertEquals(10_000_000L, payload.totalActiveDebtPaidToman)
        assertEquals(33, payload.debtSettlementProgressPercent)
        assertEquals(2, payload.activeDebts.first().unpaidInstallmentsCount)

        // Savings progress: 20M / 40M = 50%
        assertEquals(1, payload.savingsGoalsCount)
        assertEquals(20_000_000L, payload.totalSavingsSavedToman)
        assertEquals(40_000_000L, payload.totalSavingsTargetToman)
        assertEquals(50, payload.savingsOverallProgressPercent)

        // Budget context
        assertEquals(12_000_000L, payload.monthlyBudgetLimitToman)
        assertEquals(7_000_000L, payload.monthlyBudgetSpentToman)
        assertEquals(5_000_000L, payload.monthlyBudgetRemainingToman)

        // Upcoming milestones: Event 1 (linked to inst 101, overdue), unlinked inst 102, Event 2 = 3 total (no dup!)
        assertEquals(3, payload.upcomingMilestonesCount)
        assertEquals(25_000_000L, payload.upcomingMilestonesTotalToman)
        assertEquals(1, payload.overdueMilestonesCount)
        assertTrue(payload.upcomingMilestones.first().isOverdue)

        val caption = com.example.export.MonthlyFinancialPdfReportEngine.buildShareCaptionFa(payload)
        assertTrue(caption.contains(payload.monthTitleFa))
        assertTrue(caption.contains("۵۰٪"))
    }

    @Test
    fun verifyVoiceExpenseAiParserEngineBilingualAndCategories() = kotlinx.coroutines.runBlocking {
        val repo: com.example.domain.VoiceExpenseAiRepository =
            com.example.domain.PlaceholderVoiceExpenseAiRepository()

        // 1. English prompt example: "Spent 500k on food"
        val resEnFood = repo.parseSpokenExpense("Spent 500k on food")
        assertTrue(resEnFood.isValidAmount)
        assertEquals(500_000L, resEnFood.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.FOOD, resEnFood.categoryIconKey)
        assertTrue(resEnFood.isPlaceholderAiResponse)
        assertTrue(resEnFood.firebaseRequiredNoticeFa.contains("Firebase"))

        // 2. Persian equivalent: "۵۰۰ هزار تومان برای خوراک خرج کردم"
        val resFaFood = repo.parseSpokenExpense("۵۰۰ هزار تومان برای خوراک خرج کردم")
        assertTrue(resFaFood.isValidAmount)
        assertEquals(500_000L, resFaFood.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.FOOD, resFaFood.categoryIconKey)

        // 3. Transport: "۲۵۰ هزار تومن کرایه اسنپ و تاکسی"
        val resTransport = repo.parseSpokenExpense("۲۵۰ هزار تومن کرایه اسنپ و تاکسی")
        assertEquals(250_000L, resTransport.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.TRANSPORT, resTransport.categoryIconKey)

        // 4. Million decimal: "Spent 1.2m on shopping and clothes"
        val resShopping = repo.parseSpokenExpense("Spent 1.2m on shopping and clothes")
        assertEquals(1_200_000L, resShopping.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.SHOPPING, resShopping.categoryIconKey)

        // 5. Explicit Rial conversion to Toman: "۶ میلیون ریال داروخانه و دکتر" -> 600,000 Toman
        val resHealthRial = repo.parseSpokenExpense("۶ میلیون ریال داروخانه و دکتر")
        assertEquals(600_000L, resHealthRial.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.HEALTH, resHealthRial.categoryIconKey)

        // 6. Spoken Persian word numbers: "پانصد هزار تومان قبض برق"
        val resWordNum = repo.parseSpokenExpense("پانصد هزار تومان قبض برق")
        assertEquals(500_000L, resWordNum.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.UTILITIES, resWordNum.categoryIconKey)
    }

    @Test
    fun verifyMonthlyBudgetCircularChartEngineModelAndThresholds() {
        val categories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 1L,
                name = "مسکن و اجاره",
                iconKey = com.example.data.BudgetCategoryIconKey.HOUSING.name,
                colorHex = com.example.data.BudgetCategoryIconKey.HOUSING.colorHex,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = 7_500_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                colorHex = com.example.data.BudgetCategoryIconKey.FOOD.colorHex,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 5_000_000L,
                actualSpentToman = 4_500_000L
            )
        )
        val report = com.example.domain.MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = 1405,
            month = 8,
            categories = categories
        )
        val model = com.example.ui.components.MonthlyBudgetCircularChartEngine.buildChartModel(report)

        assertTrue(model.hasConfiguredCategories)
        assertEquals(15_000_000L, model.totalLimitToman)
        assertEquals(12_000_000L, model.totalSpentToman)
        assertEquals(3_000_000L, model.remainingBudgetToman)
        assertEquals(0L, model.overspentToman)
        assertEquals(80, model.utilizationPercent)
        assertEquals(0.80f, model.clampedProgressFraction, 0.001f)
        assertEquals(com.example.domain.BudgetCategoryStatus.WARNING, model.overallStatus)
        assertEquals(2, model.slices.size)

        // Verify fallback when no categories exist yet
        val emptyReport = com.example.domain.MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = 1405,
            month = 8,
            categories = emptyList()
        )
        val fallbackModel = com.example.ui.components.MonthlyBudgetCircularChartEngine.buildChartModel(
            report = emptyReport,
            fallbackMonthlyBudgetLimitToman = 20_000_000L,
            fallbackSpentToman = 25_000_000L
        )
        assertEquals(20_000_000L, fallbackModel.totalLimitToman)
        assertEquals(25_000_000L, fallbackModel.totalSpentToman)
        assertEquals(5_000_000L, fallbackModel.overspentToman)
        assertEquals(125, fallbackModel.utilizationPercent)
        assertEquals(1.0f, fallbackModel.clampedProgressFraction, 0.001f)
        assertEquals(0.25f, fallbackModel.overspendFraction, 0.001f)
        assertEquals(com.example.domain.BudgetCategoryStatus.OVER_BUDGET, fallbackModel.overallStatus)
    }

    @Test
    fun verifyDebtSnowballVisualizationEnginePayoffOrderAndRolloverCascade() {
        val sampleDebts = listOf(
            com.example.domain.CalculatorDebtItem(
                id = "d_large",
                name = "وام بزرگ مسکن",
                balanceToman = 90_000_000L,
                annualInterestRatePercent = 18.0,
                minimumPaymentToman = 4_000_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "d_small",
                name = "خرید اقساطی اسنپ‌پی",
                balanceToman = 6_000_000L,
                annualInterestRatePercent = 0.0,
                minimumPaymentToman = 1_500_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "d_mid",
                name = "وام کارت اعتباری",
                balanceToman = 24_000_000L,
                annualInterestRatePercent = 23.0,
                minimumPaymentToman = 2_000_000L
            )
        )
        val extraMonthly = 1_500_000L
        val report = com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
            debts = sampleDebts,
            extraMonthlyPaymentToman = extraMonthly,
            startDateJalali = "1405/08/01"
        )
        val vizModel = com.example.ui.components.DebtSnowballVisualizationEngine.buildSnowballVisualizationModel(
            report = report,
            strategy = com.example.domain.DebtPayoffStrategy.SNOWBALL
        )

        assertEquals(3, vizModel.steps.size)
        // Step 1 in Snowball order MUST be the smallest balance debt ("d_small" = 6M)
        val step1 = vizModel.steps[0]
        assertEquals(1, step1.rank)
        assertEquals("d_small", step1.debt.id)
        assertEquals(0, step1.attackStartMonthIndex)
        assertEquals(0L, step1.rolledOverFromPreviousDebtsToman)
        // Step 1 total attack power = 1.5M base + 0 rollover + 1.5M extra = 3.0M (2.0x multiplier)
        assertEquals(3_000_000L, step1.totalSnowballAttackPowerToman)
        assertEquals(2.0f, step1.snowballGrowthMultiplier, 0.01f)

        // Step 2 MUST be the medium balance debt ("d_mid" = 24M) and inherit step 1's 1.5M freed payment
        val step2 = vizModel.steps[1]
        assertEquals(2, step2.rank)
        assertEquals("d_mid", step2.debt.id)
        assertEquals(1_500_000L, step2.rolledOverFromPreviousDebtsToman)
        // Step 2 total attack power = 2.0M base + 1.5M rollover + 1.5M extra = 5.0M
        assertEquals(5_000_000L, step2.totalSnowballAttackPowerToman)
        assertTrue(step2.payoffMonthIndex >= step1.payoffMonthIndex)

        // Step 3 MUST be the largest balance debt ("d_large" = 90M) and inherit 1.5M + 2.0M = 3.5M freed payments
        val step3 = vizModel.steps[2]
        assertEquals(3, step3.rank)
        assertEquals("d_large", step3.debt.id)
        assertEquals(3_500_000L, step3.rolledOverFromPreviousDebtsToman)
        // Step 3 total attack power = 4.0M base + 3.5M rollover + 1.5M extra = 9.0M
        assertEquals(9_000_000L, step3.totalSnowballAttackPowerToman)
        assertTrue(vizModel.totalMonthsSaved > 0)
    }

    @Test
    fun verifyRecurringMonthlyBillsAutomaticBudgetSubtractionAndCycles() {
        val bills = listOf(
            // 1. Rent: 12,000,000 Toman / Month (active, auto-deduct, paid this month)
            com.example.data.RecurringBillEntity(
                id = 1L,
                title = "اجاره‌بهای آپارتمان",
                category = com.example.data.RecurringBillCategory.RENT_HOUSING.name,
                amountToman = 12_000_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 1,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = "1405/08"
            ),
            // 2. Streaming Subscription: 1,500,000 Toman Quarterly -> 500,000 Toman / Month (active, auto-deduct)
            com.example.data.RecurringBillEntity(
                id = 2L,
                title = "اشتراک ۳ ماهه فیلیمو",
                category = com.example.data.RecurringBillCategory.SUBSCRIPTION.name,
                amountToman = 1_500_000L,
                billingCycle = com.example.data.RecurringBillingCycle.QUARTERLY.name,
                dueDayOfMonth = 15,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = ""
            ),
            // 3. Annual Cloud & Domain Subscription: 2,400,000 Toman Yearly -> 200,000 Toman / Month (active, auto-deduct)
            com.example.data.RecurringBillEntity(
                id = 3L,
                title = "اشتراک سالانه فضای ابری",
                category = com.example.data.RecurringBillCategory.SUBSCRIPTION.name,
                amountToman = 2_400_000L,
                billingCycle = com.example.data.RecurringBillingCycle.YEARLY.name,
                dueDayOfMonth = 20,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = ""
            ),
            // 4. Fiber Internet: 800,000 Toman / Month (active, auto-deduct)
            com.example.data.RecurringBillEntity(
                id = 4L,
                title = "اینترنت فیبر نوری",
                category = com.example.data.RecurringBillCategory.UTILITIES_INTERNET.name,
                amountToman = 800_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 10,
                isActive = true,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = ""
            ),
            // 5. Paused Gym Membership: 1,500,000 Toman / Month (isActive = false -> excluded from subtraction)
            com.example.data.RecurringBillEntity(
                id = 5L,
                title = "باشگاه ورزشی (معلق)",
                category = com.example.data.RecurringBillCategory.INSURANCE_EDUCATION.name,
                amountToman = 1_500_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 5,
                isActive = false,
                autoDeductFromBudget = true,
                lastPaidYearMonthJalali = ""
            )
        )

        val grossProjectedBudget = 30_000_000L
        val variableCategorySpent = 6_500_000L

        val report = com.example.domain.RecurringMonthlyBillsEngine.buildBudgetImpactReport(
            yearMonthJalali = "1405/08",
            bills = bills,
            grossProjectedBudgetToman = grossProjectedBudget,
            actualVariableCategorySpentToman = variableCategorySpent,
            todayDayOfMonth = 12
        )

        // Active bills total = 12,000,000 + 500,000 + 200,000 + 800,000 = 13,500,000 Toman
        assertEquals(13_500_000L, report.activeRecurringBillsTotalToman)
        assertEquals(13_500_000L, report.autoDeductedRecurringBillsToman)
        assertEquals(12_000_000L, report.rentAndHousingMonthlyToman)
        assertEquals(700_000L, report.subscriptionsMonthlyToman)
        assertEquals(800_000L, report.utilitiesAndOtherMonthlyToman)

        // Paid vs Unpaid in 1405/08
        assertEquals(12_000_000L, report.paidThisMonthRecurringBillsToman)
        assertEquals(1_500_000L, report.unpaidThisMonthRecurringBillsToman)

        // Automatic subtraction from projected budget: 30,000,000 - 13,500,000 = 16,500,000 Toman
        assertEquals(16_500_000L, report.netProjectedBudgetAfterBillsToman)
        // Net remaining after variable spending: 16,500,000 - 6,500,000 = 10,000,000 Toman
        assertEquals(10_000_000L, report.netRemainingBudgetAfterBillsAndVariableToman)
        assertEquals(0L, report.projectedBudgetDeficitToman)
        assertEquals(45, report.billsShareOfProjectedBudgetPercent)
        assertTrue(!report.isBillsExceedingProjectedBudget)
        assertTrue(!report.isCombinedExceedingProjectedBudget)
    }

    @Test
    fun verifyMonthlyBudgetSpendingAlertEvaluator50And80And100PercentThresholds() {
        // Total limit = 20,000,000 Toman (10M Housing + 10M Food)
        fun categoriesWithSpent(housingSpent: Long, foodSpent: Long) = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 1L,
                name = "مسکن و اجاره",
                iconKey = com.example.data.BudgetCategoryIconKey.HOUSING.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = housingSpent
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = foodSpent
            )
        )

        // 1. Safe Zone (<50%): 8,000,000 / 20,000,000 = 40%
        val safeEval = com.example.notification.MonthlyBudgetSpendingAlertEvaluator.evaluateCurrentMonthBudget(
            year = 1405,
            month = 8,
            categories = categoriesWithSpent(4_000_000L, 4_000_000L)
        )
        assertEquals(40, safeEval.utilizationPercent)
        assertEquals(com.example.notification.BudgetSpendingMilestoneTier.NONE, safeEval.highestReachedTier)
        assertTrue(!safeEval.shouldNotify)
        assertEquals(2_000_000L, safeEval.amountToNextMilestoneToman) // 2M left until 50% (10M)

        // 2. 50% Milestone Reached: 10,000,000 / 20,000,000 = 50%
        val tier50Eval = com.example.notification.MonthlyBudgetSpendingAlertEvaluator.evaluateCurrentMonthBudget(
            year = 1405,
            month = 8,
            categories = categoriesWithSpent(6_000_000L, 4_000_000L)
        )
        assertEquals(50, tier50Eval.utilizationPercent)
        assertEquals(
            com.example.notification.BudgetSpendingMilestoneTier.TIER_50_HALFWAY,
            tier50Eval.highestReachedTier
        )
        assertTrue(tier50Eval.shouldNotify)
        assertTrue(tier50Eval.checkpoints[0].isReached) // 50% reached
        assertTrue(!tier50Eval.checkpoints[1].isReached) // 80% not reached yet
        assertEquals(6_000_000L, tier50Eval.amountToNextMilestoneToman) // 6M left until 80% (16M)

        // 3. 80% Milestone Reached: 16,400,000 / 20,000,000 = 82%
        val tier80Eval = com.example.notification.MonthlyBudgetSpendingAlertEvaluator.evaluateCurrentMonthBudget(
            year = 1405,
            month = 8,
            categories = categoriesWithSpent(10_000_000L, 6_400_000L)
        )
        assertEquals(82, tier80Eval.utilizationPercent)
        assertEquals(
            com.example.notification.BudgetSpendingMilestoneTier.TIER_80_WARNING,
            tier80Eval.highestReachedTier
        )
        assertTrue(tier80Eval.shouldNotify)
        assertTrue(tier80Eval.checkpoints[0].isReached) // 50% reached
        assertTrue(tier80Eval.checkpoints[1].isReached) // 80% reached
        assertTrue(!tier80Eval.checkpoints[2].isReached) // 100% not reached yet
        assertEquals(3_600_000L, tier80Eval.amountToNextMilestoneToman) // 3.6M left until 100% (20M)

        // 4. 100% Milestone Reached / Exceeded: 21,000,000 / 20,000,000 = 105%
        val tier100Eval = com.example.notification.MonthlyBudgetSpendingAlertEvaluator.evaluateCurrentMonthBudget(
            year = 1405,
            month = 8,
            categories = categoriesWithSpent(10_000_000L, 11_000_000L)
        )
        assertEquals(105, tier100Eval.utilizationPercent)
        assertEquals(
            com.example.notification.BudgetSpendingMilestoneTier.TIER_100_LIMIT_REACHED,
            tier100Eval.highestReachedTier
        )
        assertTrue(tier100Eval.shouldNotify)
        assertEquals(1_000_000L, tier100Eval.overspentToman)
        assertTrue(tier100Eval.checkpoints.all { it.isReached })
    }

    @Test
    fun verifyCustomSavingsGoalsDailyAndMonthlySaveToReachRequirements() {
        // 1. Direct Save-to-Reach requirement calculation:
        // Target = 60,000,000 Toman, Current Available Funds = 15,000,000 Toman -> Remaining = 45,000,000 Toman
        // From 1405/08/01 to 1405/11/01 = 30 (Aban) + 30 (Azar) + 30 (Dey) = 90 days (3 months)
        val calc = com.example.domain.CustomSavingsGoalsEngine.calculateSaveToReachRequirements(
            targetAmountToman = 60_000_000L,
            currentAvailableFundsToman = 15_000_000L,
            targetDateJalali = "1405/11/01",
            todayJalali = "1405/08/01"
        )
        assertEquals(45_000_000L, calc.remainingToSaveToman)
        assertEquals(90, calc.daysRemaining)
        assertEquals(3, calc.monthsRemaining)
        // Daily: 45,000,000 / 90 = 500,000 Toman/day
        assertEquals(500_000L, calc.requiredDailySaveToman)
        // Monthly: 45,000,000 / 3 = 15,000,000 Toman/month
        assertEquals(15_000_000L, calc.requiredMonthlySaveToman)
        assertTrue(!calc.isPastDue)
        assertTrue(!calc.isAlreadyCovered)

        // 2. Portfolio evaluation with available budget surplus reducing net save-to-reach requirements
        val budgetCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 10L,
                name = "تفریح و سفر",
                iconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 12_000_000L,
                actualSpentToman = 3_000_000L // 9,000,000 Toman unspent available funds
            )
        )
        val budgetReport = com.example.domain.MonthlyBudgetTrackerEngine.buildMonthlyReport(
            year = 1405,
            month = 8,
            categories = budgetCategories
        )
        val goals = listOf(
            com.example.data.SavingsGoalEntity(
                id = 1L,
                title = "سفر زمستانی",
                category = com.example.data.SavingsGoalCategory.TRAVEL.name,
                targetAmountToman = 39_000_000L,
                savedAmountToman = 9_000_000L, // Remaining = 30,000,000 Toman over 60 days
                monthlyContributionTargetToman = 15_000_000L,
                targetDateJalali = "1405/10/01",
                linkedBudgetCategoryId = 10L
            )
        )
        val portfolio = com.example.domain.CustomSavingsGoalsEngine.evaluatePortfolio(
            goals = goals,
            budgetReport = budgetReport,
            budgetCategories = budgetCategories,
            monthlyIncomeToman = 45_000_000L,
            currentMonthDebtDueToman = 10_000_000L,
            todayJalali = "1405/08/01"
        )
        assertEquals(1, portfolio.goals.size)
        val item = portfolio.goals.first()
        assertEquals(30_000_000L, item.remainingToTargetToman)
        assertEquals(60, item.daysRemainingToTargetDate)
        // Base daily requirement: 30,000,000 / 60 = 500,000 Toman/day
        assertEquals(500_000L, item.requiredDailySaveToReachToman)
        // Base monthly requirement: 30,000,000 / 2 = 15,000,000 Toman/month
        assertEquals(15_000_000L, item.requiredMonthlySaveToReachToman)
        // Linked budget category has 9,000,000 Toman available funds
        assertEquals(9_000_000L, item.allocatedAvailableFundsToman)
        assertEquals(21_000_000L, item.netGapAfterAvailableFundsToman)
        // After applying 9,000,000 available funds: 21,000,000 / 60 = 350,000 Toman/day
        assertEquals(350_000L, item.requiredDailyAfterAvailableFundsToman)
        assertEquals(10_500_000L, item.requiredMonthlyAfterAvailableFundsToman)
    }

    @Test
    fun verifyHistoricalTransactionCsvAuditExportEngine() {
        val counterparties = listOf(
            com.example.data.CounterpartyEntity(
                id = 1L,
                name = "بانک ملت",
                category = com.example.data.EntityCategory.BANK.name
            )
        )
        val obligations = listOf(
            com.example.data.ObligationEntity(
                id = 10L,
                counterpartyId = 1L,
                title = "وام مسکن",
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                principalAmountToman = 100_000_000L,
                installmentCount = 12,
                firstDueDateJalali = "1405/08/10"
            )
        )
        val installments = listOf(
            com.example.data.InstallmentEntity(
                id = 100L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط ۱, وام مسکن", // includes comma to verify RFC-4180 CSV escaping
                dueDateJalali = "1405/08/10",
                paidDateJalali = "1405/08/09",
                amountToman = 8_500_000L,
                paidAmountToman = 8_500_000L,
                status = com.example.data.InstallmentStatus.PAID.name,
                trackingCode = "TRK-991"
            )
        )
        val subRecords = listOf(
            com.example.data.LedgerSubRecordEntity(
                id = 200L,
                obligationId = 10L,
                title = "پرداخت علی‌الحساب",
                dateJalali = "1405/08/12",
                amountToman = 2_000_000L,
                recordType = com.example.data.SubRecordType.PAYMENT.name,
                receiptCode = "RCP-77"
            )
        )
        val budgetCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 300L,
                name = "خوراک و خانه",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = 6_400_000L
            )
        )
        val recurringBills = listOf(
            com.example.data.RecurringBillEntity(
                id = 400L,
                title = "اشتراک اینترنت فیبر نوری",
                category = com.example.data.RecurringBillCategory.UTILITIES_INTERNET.name,
                amountToman = 600_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 5,
                lastPaidYearMonthJalali = "1405/08"
            )
        )
        val savingsGoals = listOf(
            com.example.data.SavingsGoalEntity(
                id = 500L,
                title = "صندوق اضطراری",
                category = com.example.data.SavingsGoalCategory.EMERGENCY_FUND.name,
                targetAmountToman = 50_000_000L,
                savedAmountToman = 20_000_000L,
                targetDateJalali = "1405/12/29"
            )
        )
        val events = listOf(
            com.example.data.EventEntity(
                id = 600L,
                title = "چک صیادی اجاره",
                eventType = com.example.data.EventType.CHECK_MATURITY.name,
                dateJalali = "1405/08/25",
                amountToman = 15_000_000L,
                isCompleted = false
            )
        )

        val auditPayload = com.example.export.HistoricalTransactionCsvExportEngine.buildHistoricalAuditPayload(
            obligations = obligations,
            installments = installments,
            subRecords = subRecords,
            counterparties = counterparties,
            budgetCategories = budgetCategories,
            recurringBills = recurringBills,
            savingsGoals = savingsGoals,
            events = events,
            scopeFilter = com.example.export.HistoricalAuditScopeFilter.ALL_TRANSACTIONS,
            todayJalali = "1405/08/15"
        )

        // All 6 historical sources must be represented
        assertEquals(6, auditPayload.rows.size)
        assertEquals(86_100_000L, auditPayload.totalGrossAmountToman)
        assertEquals(37_500_000L, auditPayload.totalSettledAmountToman)

        val csvText = com.example.export.HistoricalTransactionCsvExportEngine.generateAuditCsvString(
            payload = auditPayload,
            useEnglishDigitsForNumbers = true,
            includeSummaryFooter = true
        )

        // Must start with UTF-8 BOM for spreadsheet compatibility
        assertTrue(csvText.startsWith("\uFEFF"))
        // Comma inside installment title must be quoted per RFC-4180
        assertTrue(csvText.contains("\"قسط ۱, وام مسکن\""))
        // Must contain all audit transaction IDs and summary row
        assertTrue(csvText.contains("INST-100"))
        assertTrue(csvText.contains("LEDGER-200"))
        assertTrue(csvText.contains("BUDGET-300"))
        assertTrue(csvText.contains("BILL-400"))
        assertTrue(csvText.contains("GOAL-500"))
        assertTrue(csvText.contains("EVENT-600"))
        assertTrue(csvText.contains("AUDIT_SUMMARY"))
    }

    @Test
    fun verifyLoanInterestCalculatorTotalInterestAndMonthlyPaymentSchedule() {
        // 1. Compound Reducing-Balance Bank Loan: 120,000,000 Toman, 23% annual rate, 12 months
        val compoundResult = com.example.domain.LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 120_000_000L,
            annualInterestRatePercent = 23.0,
            durationValue = 12,
            durationUnit = com.example.domain.LoanDurationUnit.MONTHS,
            startDateJalali = "1405/08/10",
            calculationMode = com.example.domain.LoanInterestCalculationMode.REDUCING_BALANCE_ANNUITY
        )
        assertTrue(compoundResult.isValid)
        assertEquals(12, compoundResult.totalMonths)
        assertEquals(12, compoundResult.schedule.size)
        assertTrue(compoundResult.totalInterestToman > 0L)
        assertEquals(
            compoundResult.principalAmountToman + compoundResult.totalInterestToman,
            compoundResult.totalRepaymentToman
        )
        // Cumulative interest paid on the final installment must equal totalInterestToman
        assertEquals(
            compoundResult.totalInterestToman,
            compoundResult.schedule.last().cumulativeInterestPaidToman
        )
        // Cumulative principal paid on the final installment must equal principalAmountToman
        assertEquals(
            compoundResult.principalAmountToman,
            compoundResult.schedule.last().cumulativePrincipalPaidToman
        )
        assertEquals(0L, compoundResult.schedule.last().remainingBalanceToman)

        // 2. Flat Simple Interest Mode: 100,000,000 Toman, 18% annual rate, 2 years (24 months)
        // Total interest = 100M * 0.18 * (24/12) = 36,000,000 Toman
        val flatResult = com.example.domain.LoanRepaymentCalculatorEngine.calculate(
            principalAmountToman = 100_000_000L,
            annualInterestRatePercent = 18.0,
            durationValue = 2,
            durationUnit = com.example.domain.LoanDurationUnit.YEARS,
            startDateJalali = "1405/01/01",
            calculationMode = com.example.domain.LoanInterestCalculationMode.FLAT_SIMPLE_INTEREST
        )
        assertTrue(flatResult.isValid)
        assertEquals(24, flatResult.totalMonths)
        assertEquals(36_000_000L, flatResult.totalInterestToman)
        assertEquals(136_000_000L, flatResult.totalRepaymentToman)
        assertEquals(1_500_000L, flatResult.averageMonthlyInterestToman)
        assertEquals(36.0, flatResult.interestToPrincipalPercent, 0.001)
        assertEquals(36_000_000L, flatResult.schedule.last().cumulativeInterestPaidToman)
        assertEquals(0L, flatResult.schedule.last().remainingBalanceToman)

        // 3. Share summary and CSV export verification
        val shareSummary = com.example.domain.LoanRepaymentCalculatorEngine.formatScheduleSummaryForShare(flatResult)
        assertTrue(shareSummary.contains("کل سود پرداختی"))
        assertTrue(shareSummary.contains("جدول زمان‌بندی پرداخت ماهانه"))

        val scheduleCsv = com.example.domain.LoanRepaymentCalculatorEngine.exportScheduleToCsvText(flatResult)
        assertTrue(scheduleCsv.contains("شماره قسط,تاریخ سررسید شمسی"))
        assertEquals(25, scheduleCsv.lines().size) // 1 header + 24 monthly rows
    }

    @Test
    fun verifyMonthlyCalendarMarksUpcomingLoanAndRecurringBillDueDates() {
        val installments = listOf(
            com.example.data.InstallmentEntity(
                id = 10L,
                obligationId = 1L,
                installmentNumber = 5,
                title = "قسط ۵ وام مسکن",
                dueDateJalali = "1405/08/18",
                amountToman = 6_000_000L,
                paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            )
        )
        val recurringBills = listOf(
            com.example.data.RecurringBillEntity(
                id = 20L,
                title = "اجاره‌بهای آپارتمان",
                category = com.example.data.RecurringBillCategory.RENT_HOUSING.name,
                amountToman = 12_000_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 1,
                isActive = true,
                lastPaidYearMonthJalali = "1405/08" // Paid this month
            ),
            com.example.data.RecurringBillEntity(
                id = 21L,
                title = "اینترنت فیبر نوری",
                category = com.example.data.RecurringBillCategory.UTILITIES_INTERNET.name,
                amountToman = 700_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 18, // Same day as the loan installment (day 18)
                isActive = true,
                lastPaidYearMonthJalali = "" // Upcoming unpaid
            ),
            com.example.data.RecurringBillEntity(
                id = 22L,
                title = "اشتراک غیرفعال",
                category = com.example.data.RecurringBillCategory.SUBSCRIPTION.name,
                amountToman = 500_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 22,
                isActive = false // Inactive bills must not be marked on calendar
            )
        )

        val monthModel = com.example.domain.PersianMonthlyEventsEngine.buildMonthModel(
            year = 1405,
            month = 8,
            events = emptyList(),
            installments = installments,
            recurringBills = recurringBills,
            filter = com.example.domain.MonthlyEventFilter.ALL,
            todayJalali = "1405/08/10"
        )

        assertEquals(1, monthModel.loanDueCount)
        assertEquals(2, monthModel.recurringBillCount)
        assertEquals(6_000_000L, monthModel.loanDueTotalAmountToman)
        assertEquals(12_700_000L, monthModel.recurringBillTotalAmountToman)
        assertEquals(6_700_000L, monthModel.upcomingPaymentAmountToman)
        assertEquals(12_000_000L, monthModel.settledPaymentAmountToman)

        // Day 18 must mark BOTH the upcoming loan due date AND the upcoming recurring bill
        val day18Cell = monthModel.cells.first { it.dayOfMonth == 18 }
        assertEquals(1, day18Cell.loanDueCount)
        assertEquals(1, day18Cell.recurringBillCount)
        assertTrue(day18Cell.hasUpcomingPayment)
        assertEquals(6_700_000L, day18Cell.totalAmountToman)

        // Filter by RECURRING_BILL only
        val billsOnlyModel = com.example.domain.PersianMonthlyEventsEngine.buildMonthModel(
            year = 1405,
            month = 8,
            events = emptyList(),
            installments = installments,
            recurringBills = recurringBills,
            filter = com.example.domain.MonthlyEventFilter.RECURRING_BILL,
            todayJalali = "1405/08/10"
        )
        assertEquals(2, billsOnlyModel.allMonthEvents.size)
        assertTrue(billsOnlyModel.allMonthEvents.all { it.eventType == com.example.data.EventType.RECURRING_BILL })
    }

    @Test
    fun verifyMonthlySpendingCategoryPieChartEngineIdentifiesBiggestExpenseDrivers() {
        val categories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 1L,
                name = "مسکن و اجاره",
                iconKey = com.example.data.BudgetCategoryIconKey.HOUSING.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 15_000_000L,
                actualSpentToman = 8_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 8_000_000L,
                actualSpentToman = 6_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 3L,
                name = "تفریح و اشتراک‌ها",
                iconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 3_000_000L,
                actualSpentToman = 2_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 4L,
                name = "حمل‌ونقل و خودرو",
                iconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 2_500_000L,
                actualSpentToman = 1_000_000L
            )
        )
        val recurringBills = listOf(
            com.example.data.RecurringBillEntity(
                id = 10L,
                title = "اجاره‌بهای آپارتمان",
                category = com.example.data.RecurringBillCategory.RENT_HOUSING.name, // maps to HOUSING
                amountToman = 3_000_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                isActive = true
            )
        )

        // 1. Combined Total Scope: Housing = 8M + 3M = 11M (55%), Food = 6M (30%), Entertainment = 2M (10%), Transport = 1M (5%) -> Total = 20M
        val combinedReport = com.example.domain.MonthlySpendingCategoryPieChartEngine.buildPieChartReport(
            year = 1405,
            month = 8,
            budgetCategories = categories,
            recurringBills = recurringBills,
            scopeMode = com.example.domain.SpendingPieScopeMode.COMBINED_TOTAL
        )
        assertTrue(combinedReport.hasSpendingData)
        assertEquals(20_000_000L, combinedReport.totalMonthlySpendingToman)
        assertEquals(17_000_000L, combinedReport.totalVariableSpendingToman)
        assertEquals(3_000_000L, combinedReport.totalRecurringBillsToman)
        assertEquals(4, combinedReport.slices.size)

        // #1 Biggest expense driver is HOUSING (55%)
        val topDriver = combinedReport.topExpenseDriver!!
        assertEquals(com.example.data.BudgetCategoryIconKey.HOUSING, topDriver.iconKey)
        assertEquals(1, topDriver.rank)
        assertTrue(topDriver.isTopExpenseDriver)
        assertEquals(11_000_000L, topDriver.totalSpentToman)
        assertEquals(55, topDriver.shareOfTotalSpendingPercent)
        assertEquals(com.example.domain.ExpenseDriverSeverity.DOMINANT_DRIVER, topDriver.driverSeverity)

        // #2 Expense driver is FOOD (30%)
        val secondDriver = combinedReport.secondExpenseDriver!!
        assertEquals(com.example.data.BudgetCategoryIconKey.FOOD, secondDriver.iconKey)
        assertEquals(2, secondDriver.rank)
        assertEquals(30, secondDriver.shareOfTotalSpendingPercent)

        // Top 3 drivers account for (11M + 6M + 2M) / 20M = 95%
        assertEquals(95, combinedReport.topThreeDriversSharePercent)

        // Total pie sweep angles across all slices must sum to 360 degrees
        val totalSweep = combinedReport.slices.sumOf { it.sweepAngleDegrees.toDouble() }.toFloat()
        assertEquals(360f, totalSweep, 0.01f)

        // 2. Variable Categories Only Scope: Total = 17M
        val variableOnly = com.example.domain.MonthlySpendingCategoryPieChartEngine.buildPieChartReport(
            year = 1405,
            month = 8,
            budgetCategories = categories,
            recurringBills = recurringBills,
            scopeMode = com.example.domain.SpendingPieScopeMode.VARIABLE_CATEGORIES_ONLY
        )
        assertEquals(17_000_000L, variableOnly.totalMonthlySpendingToman)
        assertEquals(8_000_000L, variableOnly.topExpenseDriver?.totalSpentToman)
    }

    @Test
    fun verifyAiRemainingMonthBudgetForecastEngineAnalyzesHistoricalPatternsAndRemainingDays() {
        val historicalAndCurrentCategories = listOf(
            // Historical Month 1405/06 (Spent 15M)
            com.example.data.BudgetCategoryEntity(
                id = 1L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/06",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = 9_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L,
                name = "حمل‌ونقل",
                iconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT.name,
                yearMonthJalali = "1405/06",
                monthlyLimitToman = 8_000_000L,
                actualSpentToman = 6_000_000L
            ),
            // Historical Month 1405/07 (Spent 16M)
            com.example.data.BudgetCategoryEntity(
                id = 3L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/07",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = 9_500_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 4L,
                name = "حمل‌ونقل",
                iconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT.name,
                yearMonthJalali = "1405/07",
                monthlyLimitToman = 8_000_000L,
                actualSpentToman = 6_500_000L
            ),
            // Current Month 1405/08 at Day 10 of 30 (Safe trajectory: spent 4.5M out of 20M limit in 10 days)
            com.example.data.BudgetCategoryEntity(
                id = 5L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 12_000_000L,
                actualSpentToman = 3_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 6L,
                name = "حمل‌ونقل",
                iconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 8_000_000L,
                actualSpentToman = 1_500_000L
            )
        )

        // 1. Safe within-budget scenario on 1405/08/10 (10 elapsed days, 20 remaining days)
        val safeForecast = com.example.domain.AiRemainingMonthBudgetForecastEngine.analyzeRemainingMonthForecast(
            budgetCategories = historicalAndCurrentCategories,
            todayJalali = "1405/08/10"
        )
        assertEquals(10, safeForecast.elapsedDays)
        assertEquals(20, safeForecast.remainingDays)
        assertEquals(30, safeForecast.totalDaysInMonth)
        assertEquals(20_000_000L, safeForecast.monthlyBudgetLimitToman)
        assertEquals(4_500_000L, safeForecast.totalSpentSoFarToman)
        assertEquals(15_500_000L, safeForecast.remainingBudgetForRestOfMonthToman)
        assertEquals(2, safeForecast.historicalMonthsAnalyzedCount)
        assertTrue(safeForecast.willStayWithinBudget)
        assertEquals(
            com.example.domain.RemainingMonthForecastVerdict.STAY_WITHIN_BUDGET,
            safeForecast.verdict
        )
        assertTrue(safeForecast.projectedVarianceToman > 0L)
        assertEquals(30, safeForecast.dailyTrajectoryPoints.size)

        // 2. Overspending scenario on 1405/08/10 (spent 12M out of 15M limit in first 10 days)
        val overspendCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 10L,
                name = "تفریح و خرید",
                iconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT.name,
                yearMonthJalali = "1405/07",
                monthlyLimitToman = 15_000_000L,
                actualSpentToman = 18_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 11L,
                name = "تفریح و خرید",
                iconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 15_000_000L,
                actualSpentToman = 12_000_000L
            )
        )
        val overspendForecast = com.example.domain.AiRemainingMonthBudgetForecastEngine.analyzeRemainingMonthForecast(
            budgetCategories = overspendCategories,
            todayJalali = "1405/08/10"
        )
        assertTrue(!overspendForecast.willStayWithinBudget)
        assertEquals(
            com.example.domain.RemainingMonthForecastVerdict.PROJECTED_OVERSPEND,
            overspendForecast.verdict
        )
        assertTrue(overspendForecast.projectedEndOfMonthTotalSpendToman > overspendForecast.monthlyBudgetLimitToman)
        assertTrue(overspendForecast.projectedVarianceToman < 0L)
        assertTrue(overspendForecast.requiredDailyReductionToman > 0L)
        assertTrue(overspendForecast.estimatedExhaustionDayOfMonth != null)

        // 3. Gemini prompt includes historical metrics and remaining-days context
        val geminiPrompt = com.example.domain.AiRemainingMonthBudgetForecastEngine.buildGeminiPrompt(
            report = overspendForecast,
            currencyUnit = com.example.core.CurrencyUnit.TOMAN
        )
        assertTrue(geminiPrompt.contains("1405/08/10"))
        assertTrue(geminiPrompt.contains("تفریح و خرید"))
    }

    @Test
    fun verifyHomeScreenQuickAddExpenseButtonEngineAndBudgetCategorySync() {
        // 1. Category inference from Persian expense titles & presets
        assertEquals(
            com.example.data.BudgetCategoryIconKey.FOOD,
            com.example.widget.QuickLogWidgetEngine.inferBudgetCategoryIconKey("خرید سوپرمارکت و میوه")
        )
        assertEquals(
            com.example.data.BudgetCategoryIconKey.TRANSPORT,
            com.example.widget.QuickLogWidgetEngine.inferBudgetCategoryIconKey("تاکسی اسنپ و بنزین")
        )
        assertEquals(
            com.example.data.BudgetCategoryIconKey.UTILITIES,
            com.example.widget.QuickLogWidgetEngine.inferBudgetCategoryIconKey("قبض برق و اینترنت")
        )
        assertEquals(
            com.example.data.BudgetCategoryIconKey.ENTERTAINMENT,
            com.example.widget.QuickLogWidgetEngine.inferBudgetCategoryIconKey("کافه و رستوران")
        )

        // 2. Updating an existing current-month budget category when recording a quick expense
        val existingCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 55L,
                name = "خوراک و سوپرمارکت",
                iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 10_000_000L,
                actualSpentToman = 2_400_000L
            )
        )
        val updatedFood = com.example.widget.QuickLogWidgetEngine.buildUpdatedOrNewBudgetCategoryForQuickExpense(
            existingCategories = existingCategories,
            title = "خرید روزمره و خواروبار",
            amountToman = 350_000L,
            selectedIconKey = com.example.data.BudgetCategoryIconKey.FOOD,
            dateJalali = "1405/08/14"
        )
        assertEquals(55L, updatedFood.id)
        assertEquals(2_750_000L, updatedFood.actualSpentToman)
        assertTrue(updatedFood.notes.contains("خرید روزمره و خواروبار"))

        // 3. Auto-creating a new current-month budget category when missing
        val newTransport = com.example.widget.QuickLogWidgetEngine.buildUpdatedOrNewBudgetCategoryForQuickExpense(
            existingCategories = existingCategories,
            title = "تاکسی فرودگاه",
            amountToman = 250_000L,
            selectedIconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT,
            dateJalali = "1405/08/14"
        )
        assertEquals(0L, newTransport.id)
        assertEquals("1405/08", newTransport.yearMonthJalali)
        assertEquals(250_000L, newTransport.actualSpentToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.TRANSPORT, newTransport.iconKeyEnum)

        // 4. Snapshot includes current month budget spending for the compact quick-add button widget
        val snapshot = com.example.widget.QuickLogWidgetEngine.buildSnapshot(
            obligations = emptyList(),
            installments = emptyList(),
            todayJalali = "1405/08/14",
            budgetCategories = listOf(updatedFood)
        )
        assertEquals(2_750_000L, snapshot.currentMonthBudgetSpentToman)
        assertEquals(10_000_000L, snapshot.currentMonthBudgetLimitToman)
    }

    @Test
    fun verifyDebtPayoffProgressTrackerPartialPaymentAllocationAndSnowballSync() {
        val counterparties = listOf(
            com.example.data.CounterpartyEntity(
                id = 1L,
                name = "اسنپ‌پی",
                category = com.example.data.EntityCategory.BNPL_PLATFORM.name
            ),
            com.example.data.CounterpartyEntity(
                id = 2L,
                name = "بانک ملت",
                category = com.example.data.EntityCategory.BANK.name
            )
        )
        val obligations = listOf(
            com.example.data.ObligationEntity(
                id = 10L,
                counterpartyId = 1L,
                title = "خرید اقساطی اسنپ‌پی",
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                principalAmountToman = 6_000_000L,
                installmentCount = 3,
                firstDueDateJalali = "1405/08/10"
            ),
            com.example.data.ObligationEntity(
                id = 20L,
                counterpartyId = 2L,
                title = "وام خرید کالا بانک ملت",
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                principalAmountToman = 20_000_000L,
                installmentCount = 2,
                firstDueDateJalali = "1405/08/15"
            ),
            // Receivable must be excluded from debt payoff tracker
            com.example.data.ObligationEntity(
                id = 30L,
                counterpartyId = 2L,
                title = "طلب شخصی",
                category = com.example.data.ObligationCategory.PERSONAL_RECEIVABLE.name,
                principalAmountToman = 5_000_000L,
                installmentCount = 1,
                firstDueDateJalali = "1405/08/20"
            )
        )
        val initialInstallments = listOf(
            com.example.data.InstallmentEntity(
                id = 101L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط ۱ اسنپ‌پی",
                dueDateJalali = "1405/08/10",
                amountToman = 2_000_000L,
                paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            com.example.data.InstallmentEntity(
                id = 102L,
                obligationId = 10L,
                installmentNumber = 2,
                title = "قسط ۲ اسنپ‌پی",
                dueDateJalali = "1405/09/10",
                amountToman = 2_000_000L,
                paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            com.example.data.InstallmentEntity(
                id = 103L,
                obligationId = 10L,
                installmentNumber = 3,
                title = "قسط ۳ اسنپ‌پی",
                dueDateJalali = "1405/10/10",
                amountToman = 2_000_000L,
                paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            com.example.data.InstallmentEntity(
                id = 201L,
                obligationId = 20L,
                installmentNumber = 1,
                title = "قسط ۱ وام بانک ملت",
                dueDateJalali = "1405/08/15",
                amountToman = 10_000_000L,
                paidAmountToman = 5_000_000L,
                status = com.example.data.InstallmentStatus.PARTIAL.name
            ),
            com.example.data.InstallmentEntity(
                id = 202L,
                obligationId = 20L,
                installmentNumber = 2,
                title = "قسط ۲ وام بانک ملت",
                dueDateJalali = "1405/09/15",
                amountToman = 10_000_000L,
                paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            )
        )

        // 1. Initial summary: ordered by Debt Snowball (smallest remaining first: 6M before 15M)
        val initialSummary = com.example.domain.DebtPayoffProgressTrackerEngine.buildPayoffProgressSummary(
            obligations = obligations,
            installments = initialInstallments,
            counterparties = counterparties,
            subRecords = emptyList()
        )
        assertEquals(2, initialSummary.items.size)
        assertEquals(2, initialSummary.activeDebtCount)
        assertEquals(0, initialSummary.paidOffDebtCount)
        assertEquals(26_000_000L, initialSummary.totalOriginalDebtToman)
        assertEquals(5_000_000L, initialSummary.totalPaidDebtToman)
        assertEquals(21_000_000L, initialSummary.totalRemainingDebtToman)

        val firstTarget = initialSummary.currentSnowballTarget
        assertTrue(firstTarget != null)
        assertEquals(10L, firstTarget!!.obligation.id)
        assertEquals(1, firstTarget.snowballRank)
        assertTrue(firstTarget.isCurrentSnowballTarget)
        assertEquals(0, firstTarget.progressPercent)

        // 2. Preview logging 3,000,000 Toman partial payment toward Snowball #1 (6M total -> 50%)
        val preview = com.example.domain.DebtPayoffProgressTrackerEngine.previewProgressAfterPayment(
            item = firstTarget,
            additionalPaymentToman = 3_000_000L
        )
        assertEquals(3_000_000L, preview.effectiveAppliedToman)
        assertEquals(3_000_000L, preview.projectedRemainingToman)
        assertEquals(50, preview.projectedProgressPercent)
        assertEquals(50, preview.deltaPercent)
        assertTrue(!preview.willSettleDebt)

        // 3. Allocate 3,000,000 Toman across installments (settles inst #1 = 2M + partial 1M on inst #2)
        val partialPlan = com.example.domain.DebtPayoffProgressTrackerEngine.planPartialPaymentAllocation(
            obligationId = 10L,
            obligationInstallments = initialInstallments,
            paymentAmountToman = 3_000_000L,
            paymentDateJalali = "1405/08/14",
            note = "پرداخت دستی اول",
            todayJalali = "1405/08/14"
        )
        assertEquals(3_000_000L, partialPlan.appliedAmountToman)
        assertEquals(2, partialPlan.updatedInstallments.size)
        assertEquals(1, partialPlan.settledInstallmentsCount)
        assertEquals(1, partialPlan.partiallyPaidInstallmentsCount)
        assertEquals(3_000_000L, partialPlan.newRemainingDebtToman)
        assertEquals(50, partialPlan.newProgressPercent)
        assertTrue(!partialPlan.becomesFullyPaidOff)
        assertEquals(com.example.data.InstallmentStatus.PAID, partialPlan.updatedInstallments[0].statusEnum)
        assertEquals(com.example.data.InstallmentStatus.PARTIAL, partialPlan.updatedInstallments[1].statusEnum)
        assertEquals(1_000_000L, partialPlan.updatedInstallments[1].paidAmountToman)

        // Apply partialPlan to installment list and log another overpayment (5,000,000 -> clamps to 3,000,000)
        val afterFirstMap = partialPlan.updatedInstallments.associateBy { it.id }
        val midInstallments = initialInstallments.map { afterFirstMap[it.id] ?: it }

        val settlePlan = com.example.domain.DebtPayoffProgressTrackerEngine.planPartialPaymentAllocation(
            obligationId = 10L,
            obligationInstallments = midInstallments,
            paymentAmountToman = 5_000_000L, // > remaining 3M, must clamp to 3M
            paymentDateJalali = "1405/08/20",
            note = "تسویه کامل اسنپ‌پی",
            todayJalali = "1405/08/20"
        )
        assertEquals(3_000_000L, settlePlan.appliedAmountToman)
        assertEquals(0L, settlePlan.newRemainingDebtToman)
        assertEquals(100, settlePlan.newProgressPercent)
        assertTrue(settlePlan.becomesFullyPaidOff)

        // 4. Verify Snowball #1 automatically promotes to Bank Mellat Loan (id = 20L)
        val afterSecondMap = settlePlan.updatedInstallments.associateBy { it.id }
        val finalInstallments = midInstallments.map { afterSecondMap[it.id] ?: it }
        val loggedSubRecords = listOf(
            com.example.data.LedgerSubRecordEntity(
                id = 1L,
                obligationId = 10L,
                title = "پرداخت جزئی بدهی",
                dateJalali = "1405/08/14",
                amountToman = 3_000_000L,
                recordType = com.example.data.SubRecordType.PAYMENT.name
            ),
            com.example.data.LedgerSubRecordEntity(
                id = 2L,
                obligationId = 10L,
                title = "تسویه نهایی بدهی (ردیاب پیشرفت)",
                dateJalali = "1405/08/20",
                amountToman = 3_000_000L,
                recordType = com.example.data.SubRecordType.PAYMENT.name
            )
        )
        val finalSummary = com.example.domain.DebtPayoffProgressTrackerEngine.buildPayoffProgressSummary(
            obligations = obligations,
            installments = finalInstallments,
            counterparties = counterparties,
            subRecords = loggedSubRecords
        )
        assertEquals(1, finalSummary.activeDebtCount)
        assertEquals(1, finalSummary.paidOffDebtCount)
        assertEquals(20L, finalSummary.currentSnowballTarget?.obligation?.id)
        assertEquals(1, finalSummary.currentSnowballTarget?.snowballRank)
        assertEquals(2, finalSummary.totalLoggedPaymentsCount)
        assertEquals(6_000_000L, finalSummary.totalLoggedManualPaymentsToman)
        assertEquals(11_000_000L, finalSummary.totalPaidDebtToman)
        assertEquals(15_000_000L, finalSummary.totalRemainingDebtToman)
    }

    @Test
    fun verifyForeignCurrencyTransactionEngineManualRateConversionAndRevaluation() {
        // 1. Convert 125.50 EUR at manual rate 80,000 Toman/EUR -> 10,040,000 Toman (100,400,000 Rial)
        val eurConversion = com.example.domain.ForeignCurrencyTransactionEngine.convertTransaction(
            title = "رزرو هتل اروپا",
            currency = com.example.domain.ForeignDebtCurrency.EUR,
            foreignAmount = 125.5,
            manualRateToman = 80_000L,
            kind = com.example.domain.ForeignTransactionKind.EXPENSE,
            note = "پرداخت با کارت بین‌المللی"
        )
        assertEquals("رزرو هتل اروپا", eurConversion.cleanTitle)
        assertEquals(10_040_000L, eurConversion.convertedAmountToman)
        assertEquals(100_400_000L, eurConversion.convertedAmountRial)
        assertTrue(eurConversion.auditNoteFa.contains("یورو"))
        assertTrue(eurConversion.auditNoteFa.contains("پرداخت با کارت بین‌المللی"))

        // 2. Convert 200 GBP at manual rate 91,000 Toman/GBP -> 18,200,000 Toman
        val gbpConversion = com.example.domain.ForeignCurrencyTransactionEngine.convertTransaction(
            title = "قرض پوندی",
            currency = com.example.domain.ForeignDebtCurrency.GBP,
            foreignAmount = 200.0,
            manualRateToman = 91_000L,
            kind = com.example.domain.ForeignTransactionKind.DEBT_LIABILITY
        )
        assertEquals(18_200_000L, gbpConversion.convertedAmountToman)

        // 3. Serialize & deserialize recorded foreign transactions round-trip
        val records = listOf(
            com.example.domain.RecordedForeignTransactionRecord(
                id = 1L,
                titleFa = eurConversion.cleanTitle,
                currency = com.example.domain.ForeignDebtCurrency.EUR,
                foreignAmount = 125.5,
                manualRateToman = 80_000L,
                convertedAmountToman = eurConversion.convertedAmountToman,
                kind = com.example.domain.ForeignTransactionKind.EXPENSE,
                budgetCategoryIconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT,
                dateJalali = "1405/08/14",
                note = "سفر کاری",
                linkedObligationId = 77L
            ),
            com.example.domain.RecordedForeignTransactionRecord(
                id = 2L,
                titleFa = gbpConversion.cleanTitle,
                currency = com.example.domain.ForeignDebtCurrency.GBP,
                foreignAmount = 200.0,
                manualRateToman = 91_000L,
                convertedAmountToman = gbpConversion.convertedAmountToman,
                kind = com.example.domain.ForeignTransactionKind.DEBT_LIABILITY,
                budgetCategoryIconKey = com.example.data.BudgetCategoryIconKey.OTHER,
                dateJalali = "1405/08/15",
                note = "",
                linkedObligationId = 78L
            )
        )
        val serialized = com.example.domain.ForeignCurrencyTransactionEngine.serializeTransactions(records)
        val restored = com.example.domain.ForeignCurrencyTransactionEngine.deserializeTransactions(serialized)
        assertEquals(2, restored.size)
        assertEquals(125.5, restored[0].foreignAmount, 0.001)
        assertEquals(80_000L, restored[0].manualRateToman)
        assertEquals(10_040_000L, restored[0].convertedAmountToman)
        assertEquals(77L, restored[0].linkedObligationId)
        assertEquals(com.example.domain.ForeignDebtCurrency.GBP, restored[1].currency)

        // 4. Summarize portfolio and verify revaluation delta when EUR manual rate rises from 80k to 84k (+502,000 Toman)
        val updatedRates = mapOf(
            com.example.domain.ForeignDebtCurrency.EUR to 84_000L,
            com.example.domain.ForeignDebtCurrency.GBP to 91_000L
        )
        val summary = com.example.domain.ForeignCurrencyTransactionEngine.summarizeTransactions(
            records = restored,
            currentManualRates = updatedRates
        )
        assertEquals(2, summary.totalCount)
        assertEquals(10_040_000L, summary.totalExpensesToman)
        assertEquals(18_200_000L, summary.totalDebtsToman)
        assertEquals(0L, summary.totalIncomeToman)
        assertEquals(28_240_000L, summary.totalRecordedVolumeToman)
        // Revalued EUR = 125.5 * 84,000 = 10,542,000 (+502,000 delta)
        assertEquals(28_742_000L, summary.totalRevaluedVolumeToman)
        assertEquals(502_000L, summary.totalFxDeltaToman)
        assertEquals(2, summary.breakdownByCurrency.size)
    }

    @Test
    fun verifyDebtPriorityRulesEngineAndSnowballVisualizationIntegration() {
        val sampleDebts = listOf(
            com.example.domain.CalculatorDebtItem(
                id = "d1",
                name = "بدهی کوچک BNPL",
                balanceToman = 3_500_000L,
                annualInterestRatePercent = 6.0,
                minimumPaymentToman = 1_200_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "d2",
                name = "وام پرهزینه کارت اعتباری",
                balanceToman = 35_000_000L,
                annualInterestRatePercent = 28.0,
                minimumPaymentToman = 2_500_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "d3",
                name = "اقساط خودرو با قسط سنگین",
                balanceToman = 50_000_000L,
                annualInterestRatePercent = 18.0,
                minimumPaymentToman = 6_000_000L
            )
        )

        // 1. Default SMALLEST_BALANCE_FIRST ranks 3.5M -> 35M -> 50M
        val smallestConfig = com.example.domain.DebtPriorityConfig(
            primaryRule = com.example.domain.DebtPriorityPrimaryRule.SMALLEST_BALANCE_FIRST
        )
        val smallestOrder = com.example.domain.DebtPriorityRulesEngine.orderCalculatorDebts(
            sampleDebts,
            smallestConfig
        )
        assertEquals(listOf("d1", "d2", "d3"), smallestOrder.map { it.id })

        // 2. HIGHEST_INTEREST_RATE_FIRST ranks 28% -> 18% -> 6%
        val highestAprConfig = com.example.domain.DebtPriorityConfig(
            primaryRule = com.example.domain.DebtPriorityPrimaryRule.HIGHEST_INTEREST_RATE_FIRST
        )
        val highestAprOrder = com.example.domain.DebtPriorityRulesEngine.orderCalculatorDebts(
            sampleDebts,
            highestAprConfig
        )
        assertEquals(listOf("d2", "d3", "d1"), highestAprOrder.map { it.id })

        // 3. HIGHEST_MONTHLY_PAYMENT_FIRST ranks 6M -> 2.5M -> 1.2M
        val highestPaymentConfig = com.example.domain.DebtPriorityConfig(
            primaryRule = com.example.domain.DebtPriorityPrimaryRule.HIGHEST_MONTHLY_PAYMENT_FIRST
        )
        val highestPaymentOrder = com.example.domain.DebtPriorityRulesEngine.orderCalculatorDebts(
            sampleDebts,
            highestPaymentConfig
        )
        assertEquals(listOf("d3", "d2", "d1"), highestPaymentOrder.map { it.id })

        // 4. Quick-Win override pulls 3.5M debt (under 5M threshold) to #1 even under HIGHEST_INTEREST_RATE_FIRST
        val quickWinOverrideConfig = highestAprConfig.copy(
            boostSmallQuickWinDebts = true,
            quickWinThresholdToman = 5_000_000L
        )
        val quickWinOrder = com.example.domain.DebtPriorityRulesEngine.orderCalculatorDebts(
            sampleDebts,
            quickWinOverrideConfig
        )
        assertEquals(listOf("d1", "d2", "d3"), quickWinOrder.map { it.id })

        // 5. High-APR Alert override pulls 28% debt (>= 24% threshold) ahead of 3.5M small debt when Quick-Win is off
        val highAprAlertConfig = smallestConfig.copy(
            prioritizeHighAprAlertDebts = true,
            highAprThresholdPercent = 24.0
        )
        val highAprAlertOrder = com.example.domain.DebtPriorityRulesEngine.orderCalculatorDebts(
            sampleDebts,
            highAprAlertConfig
        )
        assertEquals("d2", highAprAlertOrder.first().id)

        // 6. Verify DebtStrategyCalculatorEngine Snowball visualization reacts directly to priorityConfig
        val reportSmallest = com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
            debts = sampleDebts,
            extraMonthlyPaymentToman = 3_000_000L,
            priorityConfig = smallestConfig
        )
        val reportHighestApr = com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
            debts = sampleDebts,
            extraMonthlyPaymentToman = 3_000_000L,
            priorityConfig = highestAprConfig
        )
        // Smallest balance Snowball eliminates the small 3.5M BNPL first, while Highest APR targets the 28% debt and pays less total interest
        assertEquals("d1", reportSmallest.snowball.milestones.first().debt.id)
        assertTrue(reportHighestApr.snowball.totalInterestPaidToman <= reportSmallest.snowball.totalInterestPaidToman)

        // Disabling autoRolloverFreedPayments increases total months/interest vs rollover enabled
        val reportNoRollover = com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
            debts = sampleDebts,
            extraMonthlyPaymentToman = 3_000_000L,
            priorityConfig = smallestConfig.copy(autoRolloverFreedPayments = false)
        )
        assertTrue(reportNoRollover.snowball.monthsToDebtFree >= reportSmallest.snowball.monthsToDebtFree)
        assertTrue(reportNoRollover.snowball.totalInterestPaidToman >= reportSmallest.snowball.totalInterestPaidToman)

        // 7. Serialization & deserialization round-trip fidelity
        val customConfig = com.example.domain.DebtPriorityConfig(
            primaryRule = com.example.domain.DebtPriorityPrimaryRule.HYBRID_BALANCED_SCORE,
            tieBreakerRule = com.example.domain.DebtPriorityTieBreakerRule.HIGHEST_MINIMUM_PAYMENT,
            boostSmallQuickWinDebts = true,
            quickWinThresholdToman = 7_500_000L,
            prioritizeHighAprAlertDebts = true,
            highAprThresholdPercent = 24.5,
            hybridInterestWeightPercent = 75,
            autoRolloverFreedPayments = false
        )
        val raw = com.example.domain.DebtPriorityRulesEngine.serializeConfig(customConfig)
        val restored = com.example.domain.DebtPriorityRulesEngine.deserializeConfig(raw)
        assertEquals(customConfig, restored)
    }

    @Test
    fun verifyCustomTransactionLabelsAndTagFilteredSpendingReports() {
        val counterparties = listOf(
            com.example.data.CounterpartyEntity(
                id = 1L,
                name = "بانک سامان",
                category = com.example.data.EntityCategory.BANK.name
            )
        )
        val obligations = listOf(
            com.example.data.ObligationEntity(
                id = 10L,
                counterpartyId = 1L,
                title = "وام دفتر کار",
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                principalAmountToman = 50_000_000L,
                installmentCount = 10,
                firstDueDateJalali = "1405/08/01"
            )
        )
        val installments = listOf(
            com.example.data.InstallmentEntity(
                id = 101L,
                obligationId = 10L,
                installmentNumber = 1,
                title = "قسط ۱ وام دفتر کار",
                dueDateJalali = "1405/08/10",
                paidDateJalali = "1405/08/10",
                amountToman = 5_000_000L,
                paidAmountToman = 5_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            )
        )
        val budgetCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 201L,
                name = "تعمیر فوری خودرو",
                iconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 4_000_000L,
                actualSpentToman = 3_000_000L,
                createdAtJalali = "1405/08/12"
            )
        )
        val recurringBills = listOf(
            com.example.data.RecurringBillEntity(
                id = 301L,
                title = "اینترنت شخصی منزل",
                category = com.example.data.RecurringBillCategory.UTILITIES_INTERNET.name,
                amountToman = 2_000_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 15,
                isActive = true
            )
        )

        // 1. Create custom tag "تعمیر خودرو" and ensure duplicate/blank rejection
        var tagState = com.example.domain.TransactionCustomTagEngine.defaultState()
        assertEquals(null, com.example.domain.TransactionCustomTagEngine.createCustomTag(tagState, "   "))
        assertEquals(null, com.example.domain.TransactionCustomTagEngine.createCustomTag(tagState, "Business"))
        val createdPair = com.example.domain.TransactionCustomTagEngine.createCustomTag(
            currentState = tagState,
            rawName = "تعمیر خودرو",
            colorHex = 0xFFF59E0B
        )!!
        tagState = createdPair.first
        val customCarTag = createdPair.second

        // 2. Assign tags to individual transactions:
        // INST-101 (5M) -> Business
        // BUDGET-201 (3M) -> Emergency + Business + customCarTag
        // BILL-301 (2M) -> Untagged
        tagState = com.example.domain.TransactionCustomTagEngine.assignTagsToTransaction(
            tagState,
            com.example.domain.TransactionCustomTagEngine.keyForInstallment(101L),
            listOf("business")
        )
        tagState = com.example.domain.TransactionCustomTagEngine.assignTagsToTransaction(
            tagState,
            com.example.domain.TransactionCustomTagEngine.keyForBudgetCategory(201L),
            listOf("emergency", "business", customCarTag.id)
        )

        val transactions = com.example.domain.TransactionCustomTagEngine.buildTaggableTransactions(
            obligations = obligations,
            installments = installments,
            subRecords = emptyList(),
            counterparties = counterparties,
            budgetCategories = budgetCategories,
            recurringBills = recurringBills,
            tagState = tagState
        )
        assertEquals(3, transactions.size)

        // 3. Filter spending report by single tag: "business" -> 5M + 3M = 8M (80% of 10M total)
        val businessReport = com.example.domain.TransactionCustomTagEngine.buildTagFilteredSpendingReport(
            transactions = transactions,
            tagState = tagState,
            selectedTagIds = setOf("business"),
            matchMode = com.example.domain.TagFilterMatchMode.ANY_TAG
        )
        assertEquals(2, businessReport.filteredTransactions.size)
        assertEquals(8_000_000L, businessReport.filteredTotalSpendingToman)
        assertEquals(80, businessReport.filteredShareOfAllSpendingPercent)
        assertEquals(1, businessReport.untaggedTransactionsCount)
        assertEquals(2_000_000L, businessReport.untaggedSpendingToman)

        // 4. Filter by ALL_TAGS ("business" AND "emergency") -> only BUDGET-201 (3M, 30%)
        val businessAndEmergency = com.example.domain.TransactionCustomTagEngine.buildTagFilteredSpendingReport(
            transactions = transactions,
            tagState = tagState,
            selectedTagIds = setOf("business", "emergency"),
            matchMode = com.example.domain.TagFilterMatchMode.ALL_TAGS
        )
        assertEquals(1, businessAndEmergency.filteredTransactions.size)
        assertEquals("BUDGET-201", businessAndEmergency.filteredTransactions.first().transactionKey)
        assertEquals(3_000_000L, businessAndEmergency.filteredTotalSpendingToman)

        // 5. Filter UNTAGGED_ONLY -> only BILL-301 (2M)
        val untaggedReport = com.example.domain.TransactionCustomTagEngine.buildTagFilteredSpendingReport(
            transactions = transactions,
            tagState = tagState,
            matchMode = com.example.domain.TagFilterMatchMode.UNTAGGED_ONLY
        )
        assertEquals(1, untaggedReport.filteredTransactions.size)
        assertEquals("BILL-301", untaggedReport.filteredTransactions.first().transactionKey)
        assertEquals(2_000_000L, untaggedReport.filteredTotalSpendingToman)

        // 6. Verify tag-filtered CSV export contains UTF-8 BOM, tags column, and summary row
        val tagCsv = com.example.domain.TransactionCustomTagEngine.exportFilteredReportToCsv(businessReport)
        assertTrue(tagCsv.startsWith("\uFEFF"))
        assertTrue(tagCsv.contains("برچسب‌های سفارشی"))
        assertTrue(tagCsv.contains("کسب‌وکار"))
        assertTrue(tagCsv.contains("TAG_REPORT_SUMMARY"))

        // 7. Verify HistoricalTransactionCsvExportEngine honors transactionTagState and filterTagIds
        val filteredAuditPayload = com.example.export.HistoricalTransactionCsvExportEngine.buildHistoricalAuditPayload(
            obligations = obligations,
            installments = installments,
            subRecords = emptyList(),
            counterparties = counterparties,
            budgetCategories = budgetCategories,
            recurringBills = recurringBills,
            transactionTagState = tagState,
            filterTagIds = setOf("emergency"),
            todayJalali = "1405/08/15"
        )
        assertEquals(1, filteredAuditPayload.rows.size)
        assertEquals("BUDGET-201", filteredAuditPayload.rows.first().auditTransactionId)
        assertTrue(filteredAuditPayload.rows.first().customTagsLabelFa.contains("اضطراری"))

        // 8. Verify serializeState / deserializeState round-trip & custom tag deletion cleanup
        val serialized = com.example.domain.TransactionCustomTagEngine.serializeState(tagState)
        val restoredState = com.example.domain.TransactionCustomTagEngine.deserializeState(serialized)
        assertEquals(tagState.tags.size, restoredState.tags.size)
        assertEquals(tagState.assignments, restoredState.assignments)

        val afterDelete = com.example.domain.TransactionCustomTagEngine.deleteCustomTag(restoredState, customCarTag.id)
        assertTrue(afterDelete.tags.none { it.id == customCarTag.id })
        assertTrue(customCarTag.id !in afterDelete.assignments["BUDGET-201"].orEmpty())
        // Preset tags cannot be deleted
        val afterPresetAttempt = com.example.domain.TransactionCustomTagEngine.deleteCustomTag(afterDelete, "business")
        assertTrue(afterPresetAttempt.tags.any { it.id == "business" })
    }

    @Test
    fun verifyRecurringMonthlySavingsGoalPaceMissNotificationEvaluator() {
        // 1. Early-month grace period (day 3 < minDay 5): even with 0 deposited, must NOT trigger alert
        val earlyGrace = com.example.notification.MonthlySavingsPaceNotificationEvaluator.evaluateRecurringGoalsPace(
            goals = listOf(
                com.example.notification.RecurringMonthlySavingsGoalInput(
                    goalKey = "primary_monthly_savings",
                    titleFa = "پس‌انداز طلایی ماه",
                    monthlyTargetToman = 10_000_000L,
                    depositedThisMonthToman = 0L,
                    isPrimaryMonthlyGoal = true
                )
            ),
            minDayOfMonthToAlert = 5,
            paceLagTolerancePercent = 15,
            todayJalali = "1405/08/03"
        )
        assertEquals(1, earlyGrace.assessments.size)
        assertEquals(com.example.notification.SavingsPaceRiskLevel.EARLY_MONTH_GRACE, earlyGrace.assessments.first().riskLevel)
        assertTrue(!earlyGrace.shouldNotify)

        // 2. On-track pace (day 15 of 30 in Aban, 5M / 10M deposited -> projected 10M, 0% deficit)
        val onTrack = com.example.notification.MonthlySavingsPaceNotificationEvaluator.evaluateRecurringGoalsPace(
            goals = listOf(
                com.example.notification.RecurringMonthlySavingsGoalInput(
                    goalKey = "primary_monthly_savings",
                    titleFa = "پس‌انداز طلایی ماه",
                    monthlyTargetToman = 10_000_000L,
                    depositedThisMonthToman = 5_000_000L,
                    isPrimaryMonthlyGoal = true
                )
            ),
            minDayOfMonthToAlert = 5,
            paceLagTolerancePercent = 15,
            todayJalali = "1405/08/15"
        )
        assertEquals(com.example.notification.SavingsPaceRiskLevel.ON_TRACK, onTrack.assessments.first().riskLevel)
        assertEquals(10_000_000L, onTrack.assessments.first().projectedMonthEndToman)
        assertEquals(0L, onTrack.assessments.first().projectedShortfallToman)
        assertTrue(!onTrack.shouldNotify)

        // 3. Behind pace (day 15 of 30, 3.5M / 10M -> projected 7M, 30% deficit >= 15% tolerance) -> AT_RISK_BEHIND_PACE
        val behindPace = com.example.notification.MonthlySavingsPaceNotificationEvaluator.evaluateRecurringGoalsPace(
            goals = listOf(
                com.example.notification.RecurringMonthlySavingsGoalInput(
                    goalKey = "primary_monthly_savings",
                    titleFa = "پس‌انداز طلایی ماه",
                    monthlyTargetToman = 10_000_000L,
                    depositedThisMonthToman = 3_500_000L,
                    isPrimaryMonthlyGoal = true
                )
            ),
            minDayOfMonthToAlert = 5,
            paceLagTolerancePercent = 15,
            todayJalali = "1405/08/15"
        )
        val behindAssessment = behindPace.assessments.first()
        assertEquals(com.example.notification.SavingsPaceRiskLevel.AT_RISK_BEHIND_PACE, behindAssessment.riskLevel)
        assertTrue(behindPace.shouldNotify)
        assertTrue(!behindPace.hasCriticalRisk)
        assertEquals(7_000_000L, behindAssessment.projectedMonthEndToman)
        assertEquals(3_000_000L, behindAssessment.projectedShortfallToman)
        assertEquals(30, behindAssessment.paceDeficitPercent)
        // Remaining 6.5M over 15 remaining days -> ceil(6_500_000 / 15) = 433_334
        assertEquals(433_334L, behindAssessment.requiredCatchUpDailyToman)
        assertTrue(behindPace.notificationTitleFa.contains("پس‌انداز طلایی ماه"))

        // 4. Critical miss risk (day 20 of 30, 2M / 10M -> projected 3M, 70% deficit >= 40%) -> CRITICAL_LIKELY_TO_MISS
        val critical = com.example.notification.MonthlySavingsPaceNotificationEvaluator.evaluateRecurringGoalsPace(
            goals = listOf(
                com.example.notification.RecurringMonthlySavingsGoalInput(
                    goalKey = "primary_monthly_savings",
                    titleFa = "صندوق خرید خانه",
                    monthlyTargetToman = 10_000_000L,
                    depositedThisMonthToman = 2_000_000L,
                    isPrimaryMonthlyGoal = true
                )
            ),
            minDayOfMonthToAlert = 5,
            paceLagTolerancePercent = 15,
            todayJalali = "1405/08/20"
        )
        assertEquals(com.example.notification.SavingsPaceRiskLevel.CRITICAL_LIKELY_TO_MISS, critical.assessments.first().riskLevel)
        assertTrue(critical.shouldNotify)
        assertTrue(critical.hasCriticalRisk)
        assertEquals(7_000_000L, critical.assessments.first().projectedShortfallToman)
        assertEquals(800_000L, critical.assessments.first().requiredCatchUpDailyToman) // 8M over 10 days

        // 5. Goal achieved (10M / 10M) -> GOAL_ACHIEVED, must NOT notify
        val achieved = com.example.notification.MonthlySavingsPaceNotificationEvaluator.evaluateRecurringGoalsPace(
            goals = listOf(
                com.example.notification.RecurringMonthlySavingsGoalInput(
                    goalKey = "primary_monthly_savings",
                    titleFa = "صندوق اضطراری",
                    monthlyTargetToman = 10_000_000L,
                    depositedThisMonthToman = 10_000_000L,
                    isPrimaryMonthlyGoal = true
                )
            ),
            todayJalali = "1405/08/20"
        )
        assertEquals(com.example.notification.SavingsPaceRiskLevel.GOAL_ACHIEVED, achieved.assessments.first().riskLevel)
        assertTrue(!achieved.shouldNotify)

        // 6. Multi-goal evaluation combining primary + custom recurring monthly savings goals
        val multiGoal = com.example.notification.MonthlySavingsPaceNotificationEvaluator.evaluateRecurringGoalsPace(
            goals = listOf(
                com.example.notification.RecurringMonthlySavingsGoalInput(
                    goalKey = "primary_monthly_savings",
                    titleFa = "هدف اصلی",
                    monthlyTargetToman = 10_000_000L,
                    depositedThisMonthToman = 5_000_000L, // on track at day 15
                    isPrimaryMonthlyGoal = true
                ),
                com.example.notification.RecurringMonthlySavingsGoalInput(
                    goalKey = "custom_goal_7",
                    titleFa = "سفر نوروزی",
                    monthlyTargetToman = 6_000_000L,
                    depositedThisMonthToman = 1_000_000L, // projected 2M -> 67% deficit -> critical
                    isPrimaryMonthlyGoal = false
                )
            ),
            todayJalali = "1405/08/15"
        )
        assertEquals(2, multiGoal.assessments.size)
        assertEquals(1, multiGoal.atRiskAssessments.size)
        assertEquals("custom_goal_7", multiGoal.atRiskAssessments.first().goalKey)
        assertTrue(multiGoal.shouldNotify)
        assertTrue(multiGoal.hasCriticalRisk)
        assertEquals("custom_goal_7:CRITICAL_LIKELY_TO_MISS", multiGoal.alertSignature)

        // 7. Monthly deposit ledger serialization round-trip and automatic reset on new Shamsi month
        val serializedLedger = com.example.notification.MonthlySavingsPaceNotificationEvaluator.serializeMonthlyDepositLedger(
            yearMonthJalali = "1405/08",
            depositsByGoalId = mapOf(7L to 1_500_000L, 12L to 3_250_000L)
        )
        val sameMonthMap = com.example.notification.MonthlySavingsPaceNotificationEvaluator.deserializeMonthlyDepositLedger(
            raw = serializedLedger,
            currentYearMonthJalali = "1405/08"
        )
        assertEquals(1_500_000L, sameMonthMap[7L])
        assertEquals(3_250_000L, sameMonthMap[12L])

        val nextMonthMap = com.example.notification.MonthlySavingsPaceNotificationEvaluator.deserializeMonthlyDepositLedger(
            raw = serializedLedger,
            currentYearMonthJalali = "1405/09"
        )
        assertTrue(nextMonthMap.isEmpty())
    }

    @Test
    fun verifyAutomatedRecurringTransactionPatternDetectionWorkflow() {
        // 1. Ledger sub-records with 3 monthly occurrences (e.g., recurring monthly internet bill)
        val subRecords = listOf(
            com.example.data.LedgerSubRecordEntity(
                id = 1L,
                obligationId = 10L,
                title = "قبض اینترنت شاتل ماه مهر",
                dateJalali = "1405/07/12",
                amountToman = 750_000L,
                recordType = com.example.data.SubRecordType.PAYMENT.name
            ),
            com.example.data.LedgerSubRecordEntity(
                id = 2L,
                obligationId = 10L,
                title = "قبض اینترنت شاتل ماه آبان",
                dateJalali = "1405/08/12",
                amountToman = 760_000L,
                recordType = com.example.data.SubRecordType.PAYMENT.name
            ),
            com.example.data.LedgerSubRecordEntity(
                id = 3L,
                obligationId = 10L,
                title = "قبض اینترنت شاتل ماه آذر",
                dateJalali = "1405/09/13",
                amountToman = 750_000L,
                recordType = com.example.data.SubRecordType.PAYMENT.name
            )
        )

        // 2. Calendar events with quarterly cadence (90 days apart) for cloud server subscription
        val events = listOf(
            com.example.data.EventEntity(
                id = 20L,
                title = "تمدید سرویس کلود آروان",
                eventType = com.example.data.EventType.RECURRING_BILL.name,
                dateJalali = "1405/04/15",
                amountToman = 1_800_000L
            ),
            com.example.data.EventEntity(
                id = 21L,
                title = "تمدید سرویس کلود آروان",
                eventType = com.example.data.EventType.RECURRING_BILL.name,
                dateJalali = "1405/07/15",
                amountToman = 1_800_000L
            )
        )

        // 3. Multi-month steady budget category (3 months steady gym/education vs volatile food)
        val budgetCategories = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 30L,
                name = "شهریه کلاس زبان",
                iconKey = com.example.data.BudgetCategoryIconKey.EDUCATION.name,
                yearMonthJalali = "1405/07",
                monthlyLimitToman = 2_500_000L,
                actualSpentToman = 2_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 31L,
                name = "شهریه کلاس زبان",
                iconKey = com.example.data.BudgetCategoryIconKey.EDUCATION.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 2_500_000L,
                actualSpentToman = 2_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 32L,
                name = "شهریه کلاس زبان",
                iconKey = com.example.data.BudgetCategoryIconKey.EDUCATION.name,
                yearMonthJalali = "1405/09",
                monthlyLimitToman = 2_500_000L,
                actualSpentToman = 2_100_000L
            ),
            // Volatile category (>25% swing) must NOT be suggested as fixed recurring bill
            com.example.data.BudgetCategoryEntity(
                id = 33L,
                name = "خرید پوشاک",
                iconKey = com.example.data.BudgetCategoryIconKey.SHOPPING.name,
                yearMonthJalali = "1405/07",
                monthlyLimitToman = 5_000_000L,
                actualSpentToman = 500_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 34L,
                name = "خرید پوشاک",
                iconKey = com.example.data.BudgetCategoryIconKey.SHOPPING.name,
                yearMonthJalali = "1405/08",
                monthlyLimitToman = 5_000_000L,
                actualSpentToman = 4_500_000L
            )
        )

        // 4. Obligation CHECK_OR_BILL for monthly apartment rent (already tracked in existingRecurringBills -> must be deduplicated!)
        val obligations = listOf(
            com.example.data.ObligationEntity(
                id = 50L,
                counterpartyId = 1L,
                title = "اجاره‌بهای ماهانه آپارتمان",
                category = com.example.data.ObligationCategory.CHECK_OR_BILL.name,
                principalAmountToman = 24_000_000L,
                installmentCount = 2,
                paymentInterval = com.example.data.PaymentInterval.MONTHLY.name,
                firstDueDateJalali = "1405/08/01"
            )
        )
        val installments = listOf(
            com.example.data.InstallmentEntity(
                id = 51L,
                obligationId = 50L,
                installmentNumber = 1,
                title = "چک اجاره آبان",
                dueDateJalali = "1405/08/01",
                amountToman = 12_000_000L
            ),
            com.example.data.InstallmentEntity(
                id = 52L,
                obligationId = 50L,
                installmentNumber = 2,
                title = "چک اجاره آذر",
                dueDateJalali = "1405/09/01",
                amountToman = 12_000_000L
            )
        )
        val existingBills = listOf(
            com.example.data.RecurringBillEntity(
                id = 100L,
                title = "اجاره‌بهای ماهانه آپارتمان",
                category = com.example.data.RecurringBillCategory.RENT_HOUSING.name,
                amountToman = 12_000_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 1,
                isActive = true,
                autoDeductFromBudget = true
            )
        )

        // 5. Foreign currency recurring SaaS subscription
        val foreignTxs = listOf(
            com.example.domain.RecordedForeignTransactionRecord(
                id = 1L,
                titleFa = "اشتراک ChatGPT Plus",
                currency = com.example.domain.ForeignDebtCurrency.USD,
                foreignAmount = 20.0,
                manualRateToman = 65_000L,
                convertedAmountToman = 1_300_000L,
                kind = com.example.domain.ForeignTransactionKind.EXPENSE,
                budgetCategoryIconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT,
                dateJalali = "1405/07/20"
            ),
            com.example.domain.RecordedForeignTransactionRecord(
                id = 2L,
                titleFa = "اشتراک ChatGPT Plus",
                currency = com.example.domain.ForeignDebtCurrency.USD,
                foreignAmount = 20.0,
                manualRateToman = 66_000L,
                convertedAmountToman = 1_320_000L,
                kind = com.example.domain.ForeignTransactionKind.EXPENSE,
                budgetCategoryIconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT,
                dateJalali = "1405/08/20"
            )
        )

        val report = com.example.domain.RecurringTransactionPatternDetectionEngine.detectRecurringPatterns(
            obligations = obligations,
            installments = installments,
            subRecords = subRecords,
            events = events,
            budgetCategories = budgetCategories,
            existingRecurringBills = existingBills,
            foreignTransactions = foreignTxs,
            todayJalali = "1405/09/15"
        )

        // Rent was already tracked -> counted in alreadyTrackedCount and NOT duplicated in suggestions
        assertEquals(1, report.alreadyTrackedCount)
        assertTrue(report.suggestions.none { it.suggestedTitleFa.contains("اجاره‌بهای") })
        // Volatile clothing budget must NOT appear
        assertTrue(report.suggestions.none { it.suggestedTitleFa.contains("پوشاک") })
        // 4 distinct unrecorded recurring patterns detected: Shatel internet, Arvan cloud (quarterly), Language class, ChatGPT Plus
        assertEquals(4, report.suggestions.size)

        val shatel = report.suggestions.first { it.suggestedTitleFa.contains("شاتل") }
        assertEquals(com.example.data.RecurringBillingCycle.MONTHLY, shatel.suggestedCycle)
        assertEquals(com.example.data.RecurringBillCategory.UTILITIES_INTERNET, shatel.suggestedCategory)
        assertEquals(750_000L, shatel.suggestedAmountToman)
        assertEquals(12, shatel.suggestedDueDayOfMonth)
        assertEquals(750_000L * 12L, shatel.annualProjectionImpactToman)
        assertTrue(shatel.confidenceScorePercent >= 80)

        val arvan = report.suggestions.first { it.suggestedTitleFa.contains("آروان") }
        assertEquals(com.example.data.RecurringBillingCycle.QUARTERLY, arvan.suggestedCycle)
        assertEquals(com.example.data.RecurringBillCategory.SUBSCRIPTION, arvan.suggestedCategory)
        assertEquals(600_000L, arvan.monthlyEquivalentToman)
        assertEquals(600_000L * 6L, arvan.sixMonthProjectionImpactToman)
        assertEquals(600_000L * 12L, arvan.annualProjectionImpactToman)

        // Verify draft conversion produces valid RecurringBillEntity ready for Room insertion
        val draft = shatel.toDraftRecurringBillEntity("1405/09")
        assertEquals(0L, draft.id)
        assertTrue(draft.autoDeductFromBudget)
        assertEquals(shatel.suggestedAmountToman, draft.amountToman)

        // Verify long-term projection totals & coverage gain
        assertEquals(12_000_000L * 12L, report.currentTrackedAnnualBillsToman)
        assertTrue(report.totalUnrecordedAnnualImpactToman > 0L)
        assertEquals(
            report.currentTrackedAnnualBillsToman + report.totalUnrecordedAnnualImpactToman,
            report.projectedAnnualBillsAfterSuggestionsToman
        )
        assertTrue(report.projectionCoverageGainPercent > 0)

        // Verify dismissal persistence round-trip & filtering
        val dismissedSerialized = com.example.domain.RecurringTransactionPatternDetectionEngine.serializeDismissedKeys(
            setOf(shatel.patternKey)
        )
        val restoredDismissed = com.example.domain.RecurringTransactionPatternDetectionEngine.deserializeDismissedKeys(
            dismissedSerialized
        )
        val reportAfterDismiss = com.example.domain.RecurringTransactionPatternDetectionEngine.detectRecurringPatterns(
            obligations = obligations,
            installments = installments,
            subRecords = subRecords,
            events = events,
            budgetCategories = budgetCategories,
            existingRecurringBills = existingBills,
            foreignTransactions = foreignTxs,
            dismissedPatternKeys = restoredDismissed,
            todayJalali = "1405/09/15"
        )
        assertEquals(1, reportAfterDismiss.dismissedCount)
        assertEquals(3, reportAfterDismiss.suggestions.size)
        assertTrue(reportAfterDismiss.suggestions.none { it.patternKey == shatel.patternKey })
    }

    @Test
    fun verifyOfflineAppLockSecurityVaultEnginePbkdf2LockoutAndAutoLock() {
        // 1. Unique per-secret random salt with PBKDF2-HMAC-SHA256
        val hashA = SecurityVaultEngine.hashWithSalt("۴۸۲۶")
        val hashB = SecurityVaultEngine.hashWithSalt("4826")
        assertTrue(hashA.startsWith("${SecurityVaultEngine.PBKDF2_PREFIX}:${SecurityVaultEngine.PBKDF2_ITERATIONS}:"))
        assertTrue(hashA != hashB)
        assertTrue(SecurityVaultEngine.verifyPin("4826", hashA))
        assertTrue(SecurityVaultEngine.verifyPin("۴۸۲۶", hashB))
        assertTrue(!SecurityVaultEngine.verifyPin("0000", hashA))
        assertTrue(!SecurityVaultEngine.needsHashUpgrade(hashA))

        // 2. Empty stored hash or blank PIN must never authenticate
        assertTrue(!SecurityVaultEngine.verifyPin("", ""))
        assertTrue(!SecurityVaultEngine.verifyPin("1234", ""))
        assertTrue(!SecurityVaultEngine.verifyPin("", hashA))

        // 3. Legacy v1 SHA-256 hash remains verifiable and flags for transparent upgrade
        val legacyHash = SecurityVaultEngine.computeLegacySha256Hex("7391")
        assertEquals(64, legacyHash.length)
        assertTrue(SecurityVaultEngine.needsHashUpgrade(legacyHash))
        assertTrue(SecurityVaultEngine.verifyPin("۷۳۹۱", legacyHash))
        assertTrue(!SecurityVaultEngine.verifyPin("1111", legacyHash))

        // 4. Recovery answer verification (case-insensitive & trimmed)
        val recoveryHash = SecurityVaultEngine.hashWithSalt("  تهران  ")
        assertTrue(SecurityVaultEngine.verifyRecoveryAnswer("تهران", recoveryHash))
        assertTrue(!SecurityVaultEngine.verifyRecoveryAnswer("شیراز", recoveryHash))
        assertTrue(!SecurityVaultEngine.verifyRecoveryAnswer("تهران", ""))

        // 5. Brute-force lockout policy escalation & cooldown countdown
        var state = com.example.core.PinLockoutState()
        val t0 = 1_700_000_000_000L
        repeat(4) {
            state = SecurityVaultEngine.recordFailedPinAttempt(state, t0)
            assertTrue(!SecurityVaultEngine.isLockedOut(state, t0))
        }
        assertEquals(4, state.failedAttempts)

        // 5th failed attempt triggers 30s cooldown
        state = SecurityVaultEngine.recordFailedPinAttempt(state, t0)
        assertEquals(5, state.failedAttempts)
        assertTrue(SecurityVaultEngine.isLockedOut(state, t0 + 1_000L))
        assertEquals(29, SecurityVaultEngine.getRemainingLockoutSeconds(state, t0 + 1_000L))
        assertTrue(!SecurityVaultEngine.isLockedOut(state, t0 + 30_000L))

        // 7th failed attempt triggers 120s cooldown
        state = SecurityVaultEngine.recordFailedPinAttempt(state, t0 + 40_000L) // 6th
        state = SecurityVaultEngine.recordFailedPinAttempt(state, t0 + 80_000L) // 7th
        assertEquals(120, SecurityVaultEngine.getRemainingLockoutSeconds(state, t0 + 80_000L))

        // 9th failed attempt triggers 300s cooldown
        state = SecurityVaultEngine.recordFailedPinAttempt(state, t0 + 210_000L) // 8th
        state = SecurityVaultEngine.recordFailedPinAttempt(state, t0 + 350_000L) // 9th
        assertEquals(300, SecurityVaultEngine.getRemainingLockoutSeconds(state, t0 + 350_000L))

        // Reset clears attempts and cooldown
        val reset = SecurityVaultEngine.resetLockoutState()
        assertEquals(0, reset.failedAttempts)
        assertEquals(0L, reset.lockoutUntilEpochMs)

        // 6. Background auto-lock timeout evaluation
        assertTrue(
            !SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = false,
                backgroundedAtEpochMs = t0,
                resumedAtEpochMs = t0 + 600_000L,
                autoLockMinutes = 0
            )
        )
        assertTrue(
            !SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = true,
                backgroundedAtEpochMs = null,
                resumedAtEpochMs = t0 + 600_000L,
                autoLockMinutes = 0
            )
        )
        // Immediate lock (0 min)
        assertTrue(
            SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = true,
                backgroundedAtEpochMs = t0,
                resumedAtEpochMs = t0 + 500L,
                autoLockMinutes = 0
            )
        )
        // 1-minute timeout
        assertTrue(
            !SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = true,
                backgroundedAtEpochMs = t0,
                resumedAtEpochMs = t0 + 59_999L,
                autoLockMinutes = 1
            )
        )
        assertTrue(
            SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = true,
                backgroundedAtEpochMs = t0,
                resumedAtEpochMs = t0 + 60_000L,
                autoLockMinutes = 1
            )
        )
        // 5-minute timeout
        assertTrue(
            !SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = true,
                backgroundedAtEpochMs = t0,
                resumedAtEpochMs = t0 + 4 * 60_000L,
                autoLockMinutes = 5
            )
        )
        assertTrue(
            SecurityVaultEngine.shouldAutoLockAfterBackground(
                hasActiveLock = true,
                backgroundedAtEpochMs = t0,
                resumedAtEpochMs = t0 + 5 * 60_000L,
                autoLockMinutes = 5
            )
        )
    }

    @Test
    fun verifyVoiceExpenseUiStateAndParsedResultModels() {
        val parsed = com.example.domain.ParsedVoiceExpenseResult(
            rawTranscript = "Spent 500k on food",
            amountToman = 500_000L,
            categoryIconKey = com.example.data.BudgetCategoryIconKey.FOOD,
            categoryNameFa = com.example.data.BudgetCategoryIconKey.FOOD.defaultNameFa,
            expenseTitleFa = "هزینه خوراک و غذا",
            matchedKeyword = "food",
            isValidAmount = true,
            isPlaceholderAiResponse = false,
            firebaseRequiredNoticeFa = "",
            aiEngineLabelFa = "هوش مصنوعی Gemini",
            aiReasoningFa = "مبلغ ۵۰۰ هزار تومان بر اساس واژه food در دسته خوراک ثبت شد.",
            confidenceScorePercent = 97
        )
        assertTrue(parsed.isValidAmount)
        assertEquals(500_000L, parsed.amountToman)
        assertEquals(com.example.data.BudgetCategoryIconKey.FOOD, parsed.categoryIconKey)
        assertTrue(!parsed.isPlaceholderAiResponse)
        assertEquals("هوش مصنوعی Gemini", parsed.aiEngineLabelFa)

        val parsingState: com.example.domain.VoiceExpenseUiState =
            com.example.domain.VoiceExpenseUiState.Parsing("Spent 500k on food")
        assertTrue(parsingState is com.example.domain.VoiceExpenseUiState.Parsing)
        val errorState: com.example.domain.VoiceExpenseUiState =
            com.example.domain.VoiceExpenseUiState.Error("خطای شبکه", "Spent 500k on food")
        assertTrue(errorState is com.example.domain.VoiceExpenseUiState.Error)
    }

    @Test
    fun verifyAnnualFinancialDashboardAggregationConsistencyAndGrowth() {
        val voiceCp = com.example.data.CounterpartyEntity(
            id = 99L,
            name = "هزینه‌های صوتی (میکروفون AI)",
            category = com.example.data.EntityCategory.PERSON.name
        )
        val bankCp = com.example.data.CounterpartyEntity(
            id = 10L,
            name = "بانک مهر",
            category = com.example.data.EntityCategory.BANK.name
        )
        val voiceOb = com.example.data.ObligationEntity(
            id = 99L,
            counterpartyId = 99L,
            title = "خوراک صوتی",
            principalAmountToman = 500_000L,
            firstDueDateJalali = "1405/03/10"
        )
        val bankOb = com.example.data.ObligationEntity(
            id = 10L,
            counterpartyId = 10L,
            title = "وام مسکن",
            principalAmountToman = 100_000_000L,
            firstDueDateJalali = "1405/01/15"
        )

        val budgets = listOf(
            // Month 1 (Farvardin): 20M spent -> with 50M income + 10M bank loan = 30M spent -> 20M savings (exceeds 10M target)
            com.example.data.BudgetCategoryEntity(
                id = 1L, name = "خوراک", yearMonthJalali = "1405/01",
                monthlyLimitToman = 25_000_000L, actualSpentToman = 20_000_000L
            ),
            // Month 2 (Ordibehesht): 25M spent + 10M loan = 35M spent -> 15M savings (exceeds 10M target)
            com.example.data.BudgetCategoryEntity(
                id = 2L, name = "خوراک", yearMonthJalali = "1405/02",
                monthlyLimitToman = 25_000_000L, actualSpentToman = 25_000_000L
            ),
            // Month 3 (Khordad, current month): 22M spent (includes mirrored voice expense!) + 10M loan = 32M spent
            com.example.data.BudgetCategoryEntity(
                id = 3L, name = "خوراک", yearMonthJalali = "1405/03",
                monthlyLimitToman = 25_000_000L, actualSpentToman = 22_000_000L
            )
        )

        val installments = listOf(
            com.example.data.InstallmentEntity(
                id = 1L, obligationId = 10L, installmentNumber = 1, title = "قسط ۱",
                dueDateJalali = "1405/01/15", paidDateJalali = "1405/01/15",
                amountToman = 10_000_000L, paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            com.example.data.InstallmentEntity(
                id = 2L, obligationId = 10L, installmentNumber = 2, title = "قسط ۲",
                dueDateJalali = "1405/02/15", paidDateJalali = "1405/02/15",
                amountToman = 10_000_000L, paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            com.example.data.InstallmentEntity(
                id = 3L, obligationId = 10L, installmentNumber = 3, title = "قسط ۳",
                dueDateJalali = "1405/03/15", paidDateJalali = "1405/03/15",
                amountToman = 10_000_000L, paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            // Mirrored voice expense in month 3 (should NOT be double-counted with budgetCategories)
            com.example.data.InstallmentEntity(
                id = 4L, obligationId = 99L, installmentNumber = 1, title = "خوراک صوتی",
                dueDateJalali = "1405/03/10", paidDateJalali = "1405/03/10",
                amountToman = 500_000L, paidAmountToman = 500_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            )
        )

        val report = com.example.domain.AnnualFinancialDashboardEngine.buildAnnualReport(
            selectedYear = 1405,
            budgetCategories = budgets,
            obligations = listOf(bankOb, voiceOb),
            installments = installments,
            counterparties = listOf(bankCp, voiceCp),
            recurringBills = emptyList(),
            events = emptyList(),
            savingsGoals = emptyList(),
            monthlyIncomeToman = 50_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            currentMonthRecordedSavingsToman = 12_000_000L,
            includeProjectedMonths = false,
            todayJalali = "1405/03/20"
        )

        assertTrue(report.hasAnyRecordedData)
        assertEquals(12, report.monthlyPoints.size)
        assertEquals(4, report.quarterlySummaries.size)

        // Month 1: 30M spending, 20M savings
        val m1 = report.monthlyPoints[0]
        assertEquals(30_000_000L, m1.totalSpendingToman)
        assertEquals(20_000_000L, m1.savingsToman)
        assertEquals(com.example.domain.MonthSavingConsistencyStatus.EXCEEDED_TARGET, m1.consistencyStatus)

        // Month 3 (current): mirrored 500k voice installment must NOT be double-counted -> exact 32M spending, 12M recorded savings
        val m3 = report.monthlyPoints[2]
        assertEquals(32_000_000L, m3.totalSpendingToman)
        assertEquals(12_000_000L, m3.savingsToman)
        assertEquals(47_000_000L, m3.cumulativeSavingsToman)
        assertEquals(77_000_000L, m3.cumulativeWealthGrowthToman) // 47M savings + 30M debt principal paid

        // Consistency & streaks: all 3 elapsed months met/exceeded the 10M target
        assertEquals(3, report.consistentMonthsCount)
        assertEquals(3, report.currentSavingStreakMonths)
        assertEquals(3, report.bestSavingStreakMonths)
        assertTrue(report.savingConsistencyScorePercent >= 80)
        assertEquals(com.example.domain.AnnualGrowthVerdict.STRONG_GROWTH, report.verdict)

        // Q1 (Bahar) aggregates months 1..3
        val spring = report.quarterlySummaries[0]
        assertEquals("بهار", spring.titleFa)
        assertEquals(97_000_000L, spring.totalSpendingToman)
        assertEquals(47_000_000L, spring.totalSavingsToman)

        // Empty year returns NO_DATA gracefully
        val emptyReport = com.example.domain.AnnualFinancialDashboardEngine.buildAnnualReport(
            selectedYear = 1403,
            budgetCategories = budgets,
            obligations = listOf(bankOb, voiceOb),
            installments = installments,
            counterparties = listOf(bankCp, voiceCp),
            recurringBills = emptyList(),
            events = emptyList(),
            savingsGoals = emptyList(),
            monthlyIncomeToman = 50_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            currentMonthRecordedSavingsToman = 0L,
            includeProjectedMonths = false,
            todayJalali = "1405/03/20"
        )
        assertTrue(!emptyReport.hasAnyRecordedData)
        assertEquals(com.example.domain.AnnualGrowthVerdict.NO_DATA, emptyReport.verdict)
    }

    @Test
    fun verifyEncryptedLocalBackupCryptoAes256GcmAndTamperDetection() {
        val samplePayload = """
            {"app":"ترازینو","schemaVersion":"2.0.0","counterparties":[{"id":1,"name":"بانک مهر ایران"}],"obligations":[{"id":10,"title":"وام خرید مسکن","principalAmountToman":250000000}],"savingsGoals":[{"id":3,"title":"صندوق اضطراری","savedAmountToman":45000000}]}
        """.trimIndent()
        val strongPassphrase = "Tarazino#Vault2026!".toCharArray()

        // 1. Passphrase strength evaluation
        assertEquals(
            com.example.core.PassphraseStrengthLevel.TOO_SHORT,
            com.example.core.EncryptedLocalBackupCrypto.evaluatePassphraseStrength("12345")
        )
        assertEquals(
            com.example.core.PassphraseStrengthLevel.FAIR,
            com.example.core.EncryptedLocalBackupCrypto.evaluatePassphraseStrength("abcdefgh")
        )
        assertEquals(
            com.example.core.PassphraseStrengthLevel.VERY_STRONG,
            com.example.core.EncryptedLocalBackupCrypto.evaluatePassphraseStrength("Tarazino#Vault2026!")
        )

        // 2. Encrypt & decrypt round-trip preserves exact Persian UTF-8 JSON
        val encrypted1 = com.example.core.EncryptedLocalBackupCrypto.encryptUtf8(
            plaintextUtf8 = samplePayload,
            passphrase = strongPassphrase.clone()
        )
        val encrypted2 = com.example.core.EncryptedLocalBackupCrypto.encryptUtf8(
            plaintextUtf8 = samplePayload,
            passphrase = strongPassphrase.clone()
        )

        // Unique random 16-byte salt + 12-byte IV guarantees distinct ciphertexts every export
        assertTrue(!encrypted1.contentEquals(encrypted2))

        // Envelope header inspection
        val envelopeInfo = com.example.core.EncryptedLocalBackupCrypto.inspectEnvelope(encrypted1)
        assertTrue(envelopeInfo != null)
        assertEquals(com.example.core.EncryptedLocalBackupCrypto.FORMAT_VERSION, envelopeInfo!!.formatVersion)
        assertEquals(com.example.core.EncryptedLocalBackupCrypto.DEFAULT_PBKDF2_ITERATIONS, envelopeInfo.pbkdf2Iterations)
        assertEquals(
            encrypted1.size - com.example.core.EncryptedLocalBackupCrypto.HEADER_SIZE_BYTES,
            envelopeInfo.ciphertextBytes
        )

        val decrypted = com.example.core.EncryptedLocalBackupCrypto.decryptUtf8(
            encryptedBytes = encrypted1,
            passphrase = strongPassphrase.clone()
        )
        assertEquals(samplePayload, decrypted)

        // 3. Wrong passphrase must fail GCM authentication
        var wrongPassReason: com.example.core.EncryptedBackupErrorReason? = null
        try {
            com.example.core.EncryptedLocalBackupCrypto.decryptUtf8(
                encryptedBytes = encrypted1,
                passphrase = "WrongPassphrase#2026!".toCharArray()
            )
        } catch (e: com.example.core.EncryptedBackupException) {
            wrongPassReason = e.reason
        }
        assertEquals(
            com.example.core.EncryptedBackupErrorReason.WRONG_PASSPHRASE_OR_TAMPERED,
            wrongPassReason
        )

        // 4. Tampering with a ciphertext byte must be detected by AES-GCM tag
        val tamperedCiphertext = encrypted1.copyOf()
        tamperedCiphertext[tamperedCiphertext.lastIndex] =
            (tamperedCiphertext[tamperedCiphertext.lastIndex].toInt() xor 0xFF).toByte()
        var tamperedCipherReason: com.example.core.EncryptedBackupErrorReason? = null
        try {
            com.example.core.EncryptedLocalBackupCrypto.decryptUtf8(
                encryptedBytes = tamperedCiphertext,
                passphrase = strongPassphrase.clone()
            )
        } catch (e: com.example.core.EncryptedBackupException) {
            tamperedCipherReason = e.reason
        }
        assertEquals(
            com.example.core.EncryptedBackupErrorReason.WRONG_PASSPHRASE_OR_TAMPERED,
            tamperedCipherReason
        )

        // 5. Tampering with authenticated header (salt byte bound as GCM AAD) must fail
        val tamperedHeader = encrypted1.copyOf()
        tamperedHeader[10] = (tamperedHeader[10].toInt() xor 0x01).toByte()
        var tamperedHeaderReason: com.example.core.EncryptedBackupErrorReason? = null
        try {
            com.example.core.EncryptedLocalBackupCrypto.decryptUtf8(
                encryptedBytes = tamperedHeader,
                passphrase = strongPassphrase.clone()
            )
        } catch (e: com.example.core.EncryptedBackupException) {
            tamperedHeaderReason = e.reason
        }
        assertEquals(
            com.example.core.EncryptedBackupErrorReason.WRONG_PASSPHRASE_OR_TAMPERED,
            tamperedHeaderReason
        )

        // 6. Invalid magic bytes / truncated file rejected cleanly
        assertEquals(
            null,
            com.example.core.EncryptedLocalBackupCrypto.inspectEnvelope("NOT_A_TZBK_FILE".toByteArray())
        )
        var invalidFormatReason: com.example.core.EncryptedBackupErrorReason? = null
        try {
            com.example.core.EncryptedLocalBackupCrypto.decryptUtf8(
                encryptedBytes = "NOT_A_TZBK_FILE".toByteArray(),
                passphrase = strongPassphrase.clone()
            )
        } catch (e: com.example.core.EncryptedBackupException) {
            invalidFormatReason = e.reason
        }
        assertEquals(
            com.example.core.EncryptedBackupErrorReason.INVALID_FORMAT,
            invalidFormatReason
        )

        // 7. Weak / short passphrase rejected on export
        var weakPassReason: com.example.core.EncryptedBackupErrorReason? = null
        try {
            com.example.core.EncryptedLocalBackupCrypto.encryptUtf8(
                plaintextUtf8 = samplePayload,
                passphrase = "12345".toCharArray()
            )
        } catch (e: com.example.core.EncryptedBackupException) {
            weakPassReason = e.reason
        }
        assertEquals(
            com.example.core.EncryptedBackupErrorReason.WEAK_PASSPHRASE,
            weakPassReason
        )
    }

    @Test
    fun verifyInflationFutureValueEngineMathAndEdgeCases() {
        // 1. Exact compound math: 100,000,000 Toman at 10% annual inflation over 5 years
        // FV = 100,000,000 * (1.10)^5 = 161,051,000 Toman
        // Real purchasing power = 100,000,000 / 1.61051 = 62,092,132 Toman
        val standard = com.example.domain.InflationFutureValueEngine.estimate(
            presentAmountToman = 100_000_000L,
            years = 5,
            annualInflationRatePercent = 10.0,
            startJalaliYear = 1405
        )
        assertTrue(standard.isValid)
        assertEquals(1410, standard.targetJalaliYear)
        assertEquals(161_051_000L, standard.futureEquivalentToman)
        assertEquals(61_051_000L, standard.totalNominalIncreaseToman)
        assertEquals(62_092_132L, standard.futurePurchasingPowerToman)
        assertEquals(37_907_868L, standard.purchasingPowerLossToman)
        assertEquals(1.61051, standard.cumulativeMultiplier, 0.0001)
        assertEquals(61.051, standard.cumulativeInflationPercent, 0.01)
        assertEquals(62.092, standard.retainedPurchasingPowerPercent, 0.01)
        assertEquals(37.908, standard.erodedPurchasingPowerPercent, 0.01)
        assertTrue(standard.priceDoublingYears != null)
        assertEquals(7.2725, standard.priceDoublingYears!!, 0.01)
        assertTrue(!standard.overflowCapped)

        // Yearly schedule has Year 0..5 (6 entries), monotonically increasing FV and decreasing purchasing power
        assertEquals(6, standard.yearlySchedule.size)
        assertEquals(100_000_000L, standard.yearlySchedule.first().futureEquivalentToman)
        assertEquals(161_051_000L, standard.yearlySchedule.last().futureEquivalentToman)
        for (i in 1 until standard.yearlySchedule.size) {
            assertTrue(standard.yearlySchedule[i].futureEquivalentToman > standard.yearlySchedule[i - 1].futureEquivalentToman)
            assertTrue(standard.yearlySchedule[i].purchasingPowerToman < standard.yearlySchedule[i - 1].purchasingPowerToman)
        }

        // 3-scenario sensitivity ordering: optimistic <= user-selected <= stress
        assertEquals(3, standard.scenarios.size)
        assertTrue(standard.scenarios[0].futureEquivalentToman <= standard.scenarios[1].futureEquivalentToman)
        assertTrue(standard.scenarios[1].futureEquivalentToman <= standard.scenarios[2].futureEquivalentToman)
        assertTrue(standard.scenarios[1].isUserSelected)

        // 2. Zero inflation edge case (0% for 10 years -> exact preservation, null doubling time)
        val zeroInfl = com.example.domain.InflationFutureValueEngine.estimate(
            presentAmountToman = 50_000_000L,
            years = 10,
            annualInflationRatePercent = 0.0,
            startJalaliYear = 1405
        )
        assertTrue(zeroInfl.isValid)
        assertEquals(50_000_000L, zeroInfl.futureEquivalentToman)
        assertEquals(50_000_000L, zeroInfl.futurePurchasingPowerToman)
        assertEquals(1.0, zeroInfl.cumulativeMultiplier, 0.00001)
        assertEquals(100.0, zeroInfl.retainedPurchasingPowerPercent, 0.00001)
        assertEquals(null, zeroInfl.priceDoublingYears)

        // 3. Decimal inflation rate (3.5% for 10 years -> 1.035^10 ≈ 1.41059876)
        val decimalRate = com.example.domain.InflationFutureValueEngine.estimate(
            presentAmountToman = 10_000_000L,
            years = 10,
            annualInflationRatePercent = 3.5,
            startJalaliYear = 1405
        )
        assertTrue(decimalRate.isValid)
        assertEquals(14_105_988L, decimalRate.futureEquivalentToman)

        // 4. Extreme compound overflow protection (200% for 50 years never wraps negative or throws)
        val extreme = com.example.domain.InflationFutureValueEngine.estimate(
            presentAmountToman = 1_000_000_000L,
            years = 50,
            annualInflationRatePercent = 200.0,
            startJalaliYear = 1405
        )
        assertTrue(extreme.isValid)
        assertTrue(extreme.overflowCapped)
        assertEquals(com.example.domain.InflationFutureValueEngine.MAX_SAFE_TOMAN, extreme.futureEquivalentToman)
        assertTrue(extreme.futurePurchasingPowerToman >= 0L)

        // 5. Validation rejections
        assertTrue(!com.example.domain.InflationFutureValueEngine.estimate(0L, 5, 30.0).isValid)
        assertTrue(!com.example.domain.InflationFutureValueEngine.estimate(-500L, 5, 30.0).isValid)
        assertTrue(!com.example.domain.InflationFutureValueEngine.estimate(10_000_000L, 0, 30.0).isValid)
        assertTrue(!com.example.domain.InflationFutureValueEngine.estimate(10_000_000L, 51, 30.0).isValid)
        assertTrue(!com.example.domain.InflationFutureValueEngine.estimate(10_000_000L, 5, -1.0).isValid)
        assertTrue(!com.example.domain.InflationFutureValueEngine.estimate(10_000_000L, 5, 250.0).isValid)
        assertTrue(!com.example.domain.InflationFutureValueEngine.estimate(10_000_000L, 5, Double.NaN).isValid)
    }

    @Test
    fun verifySavingsGoalCalendarHeatmapEngineClassificationAndStreaks() {
        // Monthly income = 50M, savings target = 10M
        // Month 1 (1405/01): spent 35M -> saved 15M (150% -> CONSISTENTLY_EXCEEDED)
        // Month 2 (1405/02): spent 40M -> saved 10M (100% -> GOAL_MET)
        // Month 3 (1405/03): spent 44M -> saved 6M  (60%  -> MODERATE_ACTIVITY)
        // Month 4 (1405/04): spent 48M -> saved 2M  (20%  -> LOW_ACTIVITY)
        // Month 5 (1405/05 - current): recorded savings 12M (120% -> CONSISTENTLY_EXCEEDED)
        // Months 6..12: future/no activity -> INACTIVE_OR_UPCOMING
        val budgets = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 1L, name = "مخارج فروردین", iconKey = "FOOD",
                yearMonthJalali = "1405/01", monthlyLimitToman = 36_000_000L, actualSpentToman = 35_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L, name = "مخارج اردیبهشت", iconKey = "FOOD",
                yearMonthJalali = "1405/02", monthlyLimitToman = 40_000_000L, actualSpentToman = 40_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 3L, name = "مخارج خرداد", iconKey = "FOOD",
                yearMonthJalali = "1405/03", monthlyLimitToman = 45_000_000L, actualSpentToman = 44_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 4L, name = "مخارج تیر", iconKey = "FOOD",
                yearMonthJalali = "1405/04", monthlyLimitToman = 48_000_000L, actualSpentToman = 48_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 5L, name = "مخارج مرداد", iconKey = "FOOD",
                yearMonthJalali = "1405/05", monthlyLimitToman = 38_000_000L, actualSpentToman = 38_000_000L
            )
        )

        val report = com.example.domain.SavingsGoalHeatmapEngine.buildHeatmapReport(
            selectedYear = 1405,
            budgetCategories = budgets,
            obligations = emptyList(),
            installments = emptyList(),
            counterparties = emptyList(),
            recurringBills = emptyList(),
            events = emptyList(),
            savingsGoals = emptyList(),
            monthlyIncomeToman = 50_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            currentMonthRecordedSavingsToman = 12_000_000L,
            todayJalali = "1405/05/20"
        )

        assertTrue(report.hasAnyRecordedData)
        assertEquals(12, report.monthCells.size)
        assertEquals(4, report.seasonRows.size)
        assertTrue(report.multiYearRows.isNotEmpty())

        // Verify per-month intensity tier classifications
        assertEquals(com.example.domain.SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED, report.monthCells[0].intensityLevel)
        assertEquals(com.example.domain.SavingsHeatmapIntensityLevel.GOAL_MET, report.monthCells[1].intensityLevel)
        assertEquals(com.example.domain.SavingsHeatmapIntensityLevel.MODERATE_ACTIVITY, report.monthCells[2].intensityLevel)
        assertEquals(com.example.domain.SavingsHeatmapIntensityLevel.LOW_ACTIVITY, report.monthCells[3].intensityLevel)
        assertEquals(com.example.domain.SavingsHeatmapIntensityLevel.CONSISTENTLY_EXCEEDED, report.monthCells[4].intensityLevel)
        assertEquals(com.example.domain.SavingsHeatmapIntensityLevel.INACTIVE_OR_UPCOMING, report.monthCells[5].intensityLevel)

        // Verify summary counts & consistency rate (3 met out of 5 evaluated = 60%)
        assertEquals(5, report.evaluatedMonthsCount)
        assertEquals(3, report.goalsMetMonthsCount)
        assertEquals(2, report.exceededMonthsCount)
        assertEquals(2, report.lowerActivityMonthsCount)
        assertEquals(1, report.moderateActivityMonthsCount)
        assertEquals(1, report.lowActivityMonthsCount)
        assertEquals(7, report.inactiveOrUpcomingCount)
        assertEquals(60, report.consistencyRatePercent)

        // Streaks: months 1..2 met (2), months 3..4 lower, month 5 met (current = 1, longest = 2)
        assertEquals(1, report.currentMetStreakMonths)
        assertEquals(2, report.longestMetStreakMonths)

        // Strongest & lowest activity month identification
        assertEquals(1, report.strongestMonth?.month)
        assertEquals(4, report.lowestActivityMonth?.month)

        // Filter matching
        assertTrue(report.monthCells[0].matchesFilter(com.example.domain.SavingsHeatmapFilterMode.GOALS_MET_ONLY))
        assertTrue(!report.monthCells[3].matchesFilter(com.example.domain.SavingsHeatmapFilterMode.GOALS_MET_ONLY))
        assertTrue(report.monthCells[3].matchesFilter(com.example.domain.SavingsHeatmapFilterMode.LOWER_ACTIVITY_ONLY))
        assertTrue(!report.monthCells[0].matchesFilter(com.example.domain.SavingsHeatmapFilterMode.LOWER_ACTIVITY_ONLY))

        // Spring season row (months 1..3): 2 met, 1 lower activity
        val spring = report.seasonRows[0]
        assertEquals("بهار", spring.titleFa)
        assertEquals(2, spring.goalsMetCount)
        assertEquals(1, spring.lowerActivityCount)

        // Empty year has no recorded data
        val emptyYear = com.example.domain.SavingsGoalHeatmapEngine.buildHeatmapReport(
            selectedYear = 1403,
            budgetCategories = budgets,
            obligations = emptyList(),
            installments = emptyList(),
            counterparties = emptyList(),
            recurringBills = emptyList(),
            events = emptyList(),
            savingsGoals = emptyList(),
            monthlyIncomeToman = 50_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            currentMonthRecordedSavingsToman = 0L,
            todayJalali = "1405/05/20"
        )
        assertTrue(!emptyYear.hasAnyRecordedData)
        assertEquals(0, emptyYear.goalsMetMonthsCount)
    }

    @Test
    fun verifyFinancialHealthCheckAnomalyDetectionAndWorkConstraints() {
        // Historical 3 months (1405/02, 1405/03, 1405/04): food ~ 10M, transport ~ 5M -> total 15M/mo
        val historicalBudgets = listOf(
            com.example.data.BudgetCategoryEntity(
                id = 1L, name = "خوراک و سوپرمارکت", iconKey = "FOOD",
                yearMonthJalali = "1405/02", monthlyLimitToman = 10_000_000L, actualSpentToman = 9_800_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L, name = "حمل‌ونقل", iconKey = "TRANSPORT",
                yearMonthJalali = "1405/02", monthlyLimitToman = 5_000_000L, actualSpentToman = 5_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 3L, name = "خوراک و سوپرمارکت", iconKey = "FOOD",
                yearMonthJalali = "1405/03", monthlyLimitToman = 10_000_000L, actualSpentToman = 10_200_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 4L, name = "حمل‌ونقل", iconKey = "TRANSPORT",
                yearMonthJalali = "1405/03", monthlyLimitToman = 5_000_000L, actualSpentToman = 4_900_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 5L, name = "خوراک و سوپرمارکت", iconKey = "FOOD",
                yearMonthJalali = "1405/04", monthlyLimitToman = 10_000_000L, actualSpentToman = 10_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 6L, name = "حمل‌ونقل", iconKey = "TRANSPORT",
                yearMonthJalali = "1405/04", monthlyLimitToman = 5_000_000L, actualSpentToman = 5_100_000L
            )
        )

        // 1. Significant deviation in current month (1405/05): food jumps to 18M (+80%) & transport to 6M -> total 24M (+60%)
        val spikedCurrent = historicalBudgets + listOf(
            com.example.data.BudgetCategoryEntity(
                id = 7L, name = "خوراک و سوپرمارکت", iconKey = "FOOD",
                yearMonthJalali = "1405/05", monthlyLimitToman = 10_000_000L, actualSpentToman = 18_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 8L, name = "حمل‌ونقل", iconKey = "TRANSPORT",
                yearMonthJalali = "1405/05", monthlyLimitToman = 5_000_000L, actualSpentToman = 6_000_000L
            )
        )

        val spikedReport = com.example.domain.FinancialHealthCheckEngine.analyze(
            budgetCategories = spikedCurrent,
            obligations = emptyList(),
            installments = emptyList(),
            counterparties = emptyList(),
            recurringBills = emptyList(),
            events = emptyList(),
            monthlyIncomeToman = 40_000_000L,
            sensitivity = com.example.domain.HealthCheckSensitivity.BALANCED,
            todayJalali = "1405/05/30"
        )
        assertEquals(3, spikedReport.historicalMonthsAnalyzedCount)
        assertEquals(15_000_000L, spikedReport.historicalMonthlyMeanToman)
        assertTrue(spikedReport.shouldNotify)
        assertTrue(spikedReport.overallDeviationPercent >= 55)
        assertTrue(spikedReport.findings.any { it.domain == com.example.domain.SpendingDeviationDomain.OVERALL_MONTHLY_SPEND })
        assertTrue(spikedReport.findings.any { it.domain == com.example.domain.SpendingDeviationDomain.CATEGORY_SPIKE })
        assertTrue(spikedReport.actionableTipsFa.isNotEmpty())
        assertTrue(spikedReport.healthScore < 70)

        // 2. Stable current month within norm (15M total) -> HEALTHY_ON_NORM, no notification
        val stableCurrent = historicalBudgets + listOf(
            com.example.data.BudgetCategoryEntity(
                id = 9L, name = "خوراک و سوپرمارکت", iconKey = "FOOD",
                yearMonthJalali = "1405/05", monthlyLimitToman = 10_000_000L, actualSpentToman = 10_100_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 10L, name = "حمل‌ونقل", iconKey = "TRANSPORT",
                yearMonthJalali = "1405/05", monthlyLimitToman = 5_000_000L, actualSpentToman = 4_900_000L
            )
        )
        val stableReport = com.example.domain.FinancialHealthCheckEngine.analyze(
            budgetCategories = stableCurrent,
            obligations = emptyList(),
            installments = emptyList(),
            counterparties = emptyList(),
            recurringBills = emptyList(),
            events = emptyList(),
            monthlyIncomeToman = 40_000_000L,
            sensitivity = com.example.domain.HealthCheckSensitivity.BALANCED,
            todayJalali = "1405/05/30"
        )
        assertEquals(com.example.domain.FinancialHealthCheckStatus.HEALTHY_ON_NORM, stableReport.status)
        assertTrue(!stableReport.shouldNotify)
        assertTrue(stableReport.healthScore >= 90)

        // 3. Sensitivity threshold test: +20% spike triggers STRICT (15%) but NOT RELAXED (40%)
        val mildSpikeCurrent = historicalBudgets + listOf(
            com.example.data.BudgetCategoryEntity(
                id = 11L, name = "خوراک و سوپرمارکت", iconKey = "FOOD",
                yearMonthJalali = "1405/05", monthlyLimitToman = 10_000_000L, actualSpentToman = 12_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 12L, name = "حمل‌ونقل", iconKey = "TRANSPORT",
                yearMonthJalali = "1405/05", monthlyLimitToman = 5_000_000L, actualSpentToman = 6_000_000L
            )
        )
        val strictEval = com.example.domain.FinancialHealthCheckEngine.analyze(
            budgetCategories = mildSpikeCurrent,
            obligations = emptyList(),
            installments = emptyList(),
            counterparties = emptyList(),
            recurringBills = emptyList(),
            events = emptyList(),
            monthlyIncomeToman = 40_000_000L,
            sensitivity = com.example.domain.HealthCheckSensitivity.STRICT,
            todayJalali = "1405/05/30"
        )
        val relaxedEval = com.example.domain.FinancialHealthCheckEngine.analyze(
            budgetCategories = mildSpikeCurrent,
            obligations = emptyList(),
            installments = emptyList(),
            counterparties = emptyList(),
            recurringBills = emptyList(),
            events = emptyList(),
            monthlyIncomeToman = 40_000_000L,
            sensitivity = com.example.domain.HealthCheckSensitivity.RELAXED,
            todayJalali = "1405/05/30"
        )
        assertTrue(strictEval.shouldNotify)
        assertTrue(!relaxedEval.shouldNotify)

        // 4. WorkManager constraints compliance
        val periodicReq = com.example.notification.FinancialHealthCheckNotificationManager.buildPeriodicWorkRequest(24L)
        assertTrue(periodicReq.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(periodicReq.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, periodicReq.workSpec.backoffPolicy)

        val immediateReq = com.example.notification.FinancialHealthCheckNotificationManager.buildImmediateWorkRequest(true)
        assertTrue(immediateReq.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(immediateReq.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, immediateReq.workSpec.backoffPolicy)
    }

    @Test
    fun verifyProactiveBudgetCoach30DayAnalysisAndDailyLimits() {
        // Scenario: Day 15 of Mordad 1405 (31-day month -> 16 days remaining).
        // Monthly income = 40M, savings target = 10M, fixed obligations (recurring) = 10M.
        // Current month variable spend over 15 days = 12M (800k/day).
        // Previous month (Tir, 31 days) variable spend = 24.8M (800k/day -> full 30-day rolling avg = 800k/day).
        val categories = listOf(
            // Previous month (1405/04)
            com.example.data.BudgetCategoryEntity(
                id = 1L, name = "خوراک و سوپرمارکت", iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/04", monthlyLimitToman = 14_000_000L, actualSpentToman = 15_500_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 2L, name = "تفریح و رستوران", iconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT.name,
                yearMonthJalali = "1405/04", monthlyLimitToman = 6_000_000L, actualSpentToman = 6_200_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 3L, name = "حمل‌ونقل و سوخت", iconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT.name,
                yearMonthJalali = "1405/04", monthlyLimitToman = 4_000_000L, actualSpentToman = 3_100_000L
            ),
            // Current month (1405/05)
            com.example.data.BudgetCategoryEntity(
                id = 4L, name = "خوراک و سوپرمارکت", iconKey = com.example.data.BudgetCategoryIconKey.FOOD.name,
                yearMonthJalali = "1405/05", monthlyLimitToman = 14_000_000L, actualSpentToman = 7_500_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 5L, name = "تفریح و رستوران", iconKey = com.example.data.BudgetCategoryIconKey.ENTERTAINMENT.name,
                yearMonthJalali = "1405/05", monthlyLimitToman = 6_000_000L, actualSpentToman = 3_000_000L
            ),
            com.example.data.BudgetCategoryEntity(
                id = 6L, name = "حمل‌ونقل و سوخت", iconKey = com.example.data.BudgetCategoryIconKey.TRANSPORT.name,
                yearMonthJalali = "1405/05", monthlyLimitToman = 4_000_000L, actualSpentToman = 1_500_000L
            )
        )
        val recurring = listOf(
            com.example.data.RecurringBillEntity(
                id = 1L,
                title = "اجاره خانه",
                category = com.example.data.RecurringBillCategory.RENT_HOUSING.name,
                amountToman = 10_000_000L,
                billingCycle = com.example.data.RecurringBillingCycle.MONTHLY.name,
                dueDayOfMonth = 1,
                isActive = true
            )
        )

        val balanced = com.example.domain.ProactiveBudgetCoachEngine.analyze(
            budgetCategories = categories,
            recurringBills = recurring,
            monthlyIncomeToman = 40_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            monthlySavingsSavedToman = 3_000_000L,
            mode = com.example.domain.BudgetCoachMode.BALANCED,
            todayJalali = "1405/05/15"
        )

        // 1. Verify exact 30-day rolling math and safe daily spending limit:
        // Remaining safe pool = 40M - 10M (savings) - 10M (fixed) - 12M (current var spent) = 8M
        // Remaining days in Mordad (31 - 15) = 16 -> 8M / 16 = 500,000 Toman/day
        assertEquals(30, balanced.activeAnalysisDaysCount)
        assertEquals(16, balanced.daysRemainingInMonth)
        assertEquals(8_000_000L, balanced.remainingSafeVariablePoolToman)
        assertEquals(500_000L, balanced.recommendedDailyVariableLimitToman)
        assertEquals(800_000L, balanced.last30DayDailyVariableAvgToman)
        assertEquals(300_000L, balanced.dailyTrimNeededToman)
        assertEquals(com.example.domain.BudgetCoachStatus.STRICT_PACE_REQUIRED, balanced.status)

        // 2. Following Coach strictly hits the 10M savings goal whereas current 30-day pace misses it
        assertEquals(10_000_000L, balanced.projectedMonthEndSavingsWithCoachToman)
        assertTrue(balanced.projectedMonthEndSavingsAtCurrentPaceToman < 10_000_000L)
        assertTrue(balanced.savingsGainFromCoachToman > 0L)
        assertTrue(balanced.noSpendDaysToCloseGap > 0)
        assertTrue(balanced.actionableTips.isNotEmpty())

        // 3. Per-category daily limits sum must never exceed overall recommended daily cap
        assertEquals(3, balanced.categoryDailyLimits.size)
        val sumCategoryDaily = balanced.categoryDailyLimits.sumOf { it.recommendedDailyLimitToman }
        assertTrue(sumCategoryDaily <= balanced.recommendedDailyVariableLimitToman)
        assertEquals(balanced.recommendedDailyVariableLimitToman, sumCategoryDaily)

        // 4. Mode strictness ordering: GENTLE daily limit >= BALANCED >= ACCELERATED
        val gentle = com.example.domain.ProactiveBudgetCoachEngine.analyze(
            budgetCategories = categories,
            recurringBills = recurring,
            monthlyIncomeToman = 40_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            monthlySavingsSavedToman = 3_000_000L,
            mode = com.example.domain.BudgetCoachMode.GENTLE,
            todayJalali = "1405/05/15"
        )
        val accelerated = com.example.domain.ProactiveBudgetCoachEngine.analyze(
            budgetCategories = categories,
            recurringBills = recurring,
            monthlyIncomeToman = 40_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            monthlySavingsSavedToman = 3_000_000L,
            mode = com.example.domain.BudgetCoachMode.ACCELERATED,
            todayJalali = "1405/05/15"
        )
        assertTrue(gentle.recommendedDailyVariableLimitToman > balanced.recommendedDailyVariableLimitToman)
        assertTrue(balanced.recommendedDailyVariableLimitToman > accelerated.recommendedDailyVariableLimitToman)

        // 5. What-If Simulator accuracy
        val simOnTarget = com.example.domain.ProactiveBudgetCoachEngine.evaluateWhatIfDailyLimit(
            report = balanced,
            chosenDailyLimitToman = 500_000L
        )
        assertTrue(simOnTarget.hitsSavingsGoal)
        assertEquals(10_000_000L, simOnTarget.projectedMonthEndSavingsToman)

        val simOverspend = com.example.domain.ProactiveBudgetCoachEngine.evaluateWhatIfDailyLimit(
            report = balanced,
            chosenDailyLimitToman = 900_000L
        )
        assertTrue(!simOverspend.hitsSavingsGoal)
        assertTrue(simOverspend.deltaVsSavingsGoalToman < 0L)

        // 6. Edge case: Savings goal already achieved
        val achieved = com.example.domain.ProactiveBudgetCoachEngine.analyze(
            budgetCategories = categories,
            recurringBills = recurring,
            monthlyIncomeToman = 40_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            monthlySavingsSavedToman = 10_500_000L,
            todayJalali = "1405/05/15"
        )
        assertEquals(com.example.domain.BudgetCoachStatus.GOAL_ALREADY_ACHIEVED, achieved.status)
        assertEquals(0L, achieved.remainingSavingsNeededToman)

        // 7. Edge case: Over-budget / zero remaining pool triggers RECOVERY_PLAN_ACTIVE with 0 daily cap
        val recovery = com.example.domain.ProactiveBudgetCoachEngine.analyze(
            budgetCategories = categories,
            recurringBills = recurring,
            monthlyIncomeToman = 25_000_000L,
            monthlySavingsTargetToman = 10_000_000L,
            monthlySavingsSavedToman = 0L,
            todayJalali = "1405/05/15"
        )
        assertEquals(com.example.domain.BudgetCoachStatus.RECOVERY_PLAN_ACTIVE, recovery.status)
        assertEquals(0L, recovery.remainingSafeVariablePoolToman)
        assertEquals(0L, recovery.recommendedDailyVariableLimitToman)
    }

    @Test
    fun verifySingleDebtExtraPaymentTimeAndInterestSavings() {
        // 1. Standard amortizing debt: 100M balance, 24% APR (2%/mo -> 2M first month interest),
        //    minimum payment 3M/mo, extra fixed monthly payment +2M/mo (total 5M/mo).
        val standard = com.example.domain.SingleDebtExtraPaymentEngine.calculate(
            com.example.domain.SingleDebtExtraPaymentInput(
                debtName = "وام بانکی ۲۴٪",
                principalBalanceToman = 100_000_000L,
                annualInterestRatePercent = 24.0,
                minimumMonthlyPaymentToman = 3_000_000L,
                extraMonthlyPaymentToman = 2_000_000L,
                startDateJalali = "1405/05/01"
            )
        )
        assertTrue(!standard.baseline.isNegativeAmortization)
        assertTrue(!standard.accelerated.isNegativeAmortization)
        // Strictly faster payoff and strictly lower interest
        assertTrue(standard.accelerated.monthsToPayoff < standard.baseline.monthsToPayoff)
        assertTrue(standard.monthsSaved > 20)
        assertEquals(standard.baseline.monthsToPayoff - standard.accelerated.monthsToPayoff, standard.monthsSaved)
        assertTrue(standard.interestSavedToman > 20_000_000L)
        assertEquals(standard.baseline.totalInterestPaidToman - standard.accelerated.totalInterestPaidToman, standard.interestSavedToman)
        assertTrue(standard.interestReductionPercent in 40..90)

        // Schedule accounting invariants: final balance == 0, sum(principal) == original balance, sum(interest) == totalInterest
        assertEquals(0L, standard.accelerated.schedule.last().endingBalanceToman)
        assertEquals(100_000_000L, standard.accelerated.schedule.sumOf { it.principalPaidToman })
        assertEquals(standard.accelerated.totalInterestPaidToman, standard.accelerated.schedule.sumOf { it.interestPaidToman })
        assertEquals(0L, standard.baseline.schedule.last().endingBalanceToman)
        assertEquals(100_000_000L, standard.baseline.schedule.sumOf { it.principalPaidToman })

        // Sensitivity ladder monotonicity: larger extra payments yield >= months saved and >= interest saved
        assertTrue(standard.extraPaymentSensitivityLadder.size >= 4)
        for (i in 1 until standard.extraPaymentSensitivityLadder.size) {
            val prev = standard.extraPaymentSensitivityLadder[i - 1]
            val curr = standard.extraPaymentSensitivityLadder[i]
            assertTrue(curr.extraMonthlyPaymentToman > prev.extraMonthlyPaymentToman)
            assertTrue(curr.monthsSaved >= prev.monthsSaved)
            assertTrue(curr.interestSavedToman >= prev.interestSavedToman)
        }

        // 2. Zero-interest (0% APR) loan: 24M balance, 2M min (12 months) + 2M extra = 4M/mo (6 months -> 6 months saved, 0 interest saved)
        val zeroApr = com.example.domain.SingleDebtExtraPaymentEngine.calculate(
            com.example.domain.SingleDebtExtraPaymentInput(
                debtName = "قرض‌الحسنه",
                principalBalanceToman = 24_000_000L,
                annualInterestRatePercent = 0.0,
                minimumMonthlyPaymentToman = 2_000_000L,
                extraMonthlyPaymentToman = 2_000_000L,
                startDateJalali = "1405/05/01"
            )
        )
        assertEquals(12, zeroApr.baseline.monthsToPayoff)
        assertEquals(6, zeroApr.accelerated.monthsToPayoff)
        assertEquals(6, zeroApr.monthsSaved)
        assertEquals(0L, zeroApr.interestSavedToman)
        assertEquals(24_000_000L, zeroApr.accelerated.totalAmountPaidToman)

        // 3. Negative amortization debt trap rescue: 100M @ 24% APR (2M/mo interest),
        //    min payment = 1.5M (trap!), extra = 2.5M (total 4M/mo -> rescues debt!)
        val trapRescue = com.example.domain.SingleDebtExtraPaymentEngine.calculate(
            com.example.domain.SingleDebtExtraPaymentInput(
                debtName = "کارت اعتباری",
                principalBalanceToman = 100_000_000L,
                annualInterestRatePercent = 24.0,
                minimumMonthlyPaymentToman = 1_500_000L,
                extraMonthlyPaymentToman = 2_500_000L,
                startDateJalali = "1405/05/01"
            )
        )
        assertTrue(trapRescue.baseline.isNegativeAmortization)
        assertTrue(!trapRescue.accelerated.isNegativeAmortization)
        assertTrue(trapRescue.breaksNegativeAmortizationTrap)
        assertEquals(2_000_001L, trapRescue.minimumBreakEvenPaymentToman)
        assertTrue(trapRescue.accelerated.monthsToPayoff in 30..45)

        // 4. Huge extra payment pays off entire debt in 1 month without negative balance or overcharge
        val singleMonthPayoff = com.example.domain.SingleDebtExtraPaymentEngine.calculate(
            com.example.domain.SingleDebtExtraPaymentInput(
                debtName = "بدهی کوتاه‌مدت",
                principalBalanceToman = 10_000_000L,
                annualInterestRatePercent = 12.0,
                minimumMonthlyPaymentToman = 1_000_000L,
                extraMonthlyPaymentToman = 50_000_000L,
                startDateJalali = "1405/05/01"
            )
        )
        assertEquals(1, singleMonthPayoff.accelerated.monthsToPayoff)
        assertEquals(100_000L, singleMonthPayoff.accelerated.totalInterestPaidToman)
        assertEquals(10_100_000L, singleMonthPayoff.accelerated.totalAmountPaidToman)
        assertEquals(0L, singleMonthPayoff.accelerated.schedule.single().endingBalanceToman)

        // 5. Validation checks
        assertTrue(!com.example.domain.SingleDebtExtraPaymentEngine.validateInput(0L, 18.0, 1_000_000L, 500_000L).isValid)
        assertTrue(!com.example.domain.SingleDebtExtraPaymentEngine.validateInput(10_000_000L, -5.0, 1_000_000L, 500_000L).isValid)
        assertTrue(!com.example.domain.SingleDebtExtraPaymentEngine.validateInput(10_000_000L, 18.0, 0L, 500_000L).isValid)
        assertTrue(!com.example.domain.SingleDebtExtraPaymentEngine.validateInput(10_000_000L, 18.0, 1_000_000L, -100L).isValid)
        assertTrue(com.example.domain.SingleDebtExtraPaymentEngine.validateInput(10_000_000L, 18.0, 1_000_000L, 500_000L).isValid)
    }

    @Test
    fun verifyDailyFinancialNewsFeedGoogleSearchParserAndCache() {
        val ctx = com.example.domain.DailyFinancialNewsUserContext(
            hasActiveDebts = true,
            hasSavingsGoal = true,
            hasMonthlyBudget = true,
            currencyLabelFa = "تومان"
        )
        val prompt = com.example.domain.DailyFinancialNewsFeedEngine.buildGoogleSearchPrompt(
            topic = com.example.domain.DailyFinancialNewsTopic.INFLATION_MARKET,
            todayJalali = "1405/09/15",
            userContext = ctx
        )
        assertTrue(prompt.contains("Google Search"))
        assertTrue(prompt.contains("1405/09/15"))
        assertTrue(prompt.contains("debt and installment management"))

        // 1. JSON parsing with optional markdown fences + Google Search grounding source matching
        val groundedJson = """
            ```json
            {
              "items": [
                {
                  "titleFa": "روند تازه تورم ماهانه و اثر آن بر سبد خانوار",
                  "summaryFa": "گزارش‌های اقتصادی امروز نشان می‌دهد هزینه‌های خوراکی در ماه جاری رشد ملایمی داشته‌اند.",
                  "personalFinanceTakeawayFa": "سقف دسته خوراک بودجه این ماه را ۵ درصد با احتیاط بیشتر مدیریت کنید.",
                  "categoryTagFa": "تورم و اقتصاد",
                  "itemType": "NEWS",
                  "sourceName": "reuters.com"
                },
                {
                  "titleFa": "قانون ۲۴ ساعت صبر قبل از خریدهای غیراضطراری",
                  "summaryFa": "به تعویق انداختن خریدهای هیجانی به مدت یک شبانه‌روز می‌تواند مخارج متغیر را تا ۱۵ درصد کاهش دهد.",
                  "personalFinanceTakeawayFa": "مبلغ صرفه‌جویی‌شده را مستقیم به هدف پس‌انداز ماهانه منتقل کنید.",
                  "categoryTagFa": "نکته پس‌انداز",
                  "itemType": "TIP",
                  "sourceName": "investopedia.com"
                }
              ]
            }
            ```
        """.trimIndent()

        val rawSources = listOf(
            com.example.domain.GroundedSearchSource(
                title = "Reuters Economy Update",
                domain = "reuters.com",
                url = "https://www.reuters.com/markets/economy-daily"
            ),
            com.example.domain.GroundedSearchSource(
                title = "Investopedia Budgeting",
                domain = "investopedia.com",
                url = "https://www.investopedia.com/personal-finance/budgeting-tips"
            ),
            // Malicious javascript: URL MUST be stripped by sanitizeHttpUrl
            com.example.domain.GroundedSearchSource(
                title = "Unsafe",
                domain = "evil.example",
                url = "javascript:alert(1)"
            )
        )

        val feed = com.example.domain.DailyFinancialNewsFeedEngine.parseGroundedResponse(
            rawText = groundedJson,
            topic = com.example.domain.DailyFinancialNewsTopic.INFLATION_MARKET,
            todayJalali = "1405/09/15",
            fetchedTimeDisplay = "09:30",
            groundingSources = rawSources,
            searchQueries = listOf("latest inflation personal finance news today"),
            modelUsed = "gemini-4-hydrogen"
        )

        assertEquals(2, feed.items.size)
        assertEquals(2, feed.sources.size) // javascript: source filtered out!
        assertEquals(com.example.domain.FinancialNewsItemType.NEWS, feed.items[0].itemType)
        assertEquals("https://www.reuters.com/markets/economy-daily", feed.items[0].sourceUrl)
        assertEquals(com.example.domain.FinancialNewsItemType.TIP, feed.items[1].itemType)
        assertEquals("https://www.investopedia.com/personal-finance/budgeting-tips", feed.items[1].sourceUrl)
        assertEquals(1, feed.searchQueries.size)

        // 2. Same-day JSON cache round-trip serialization/deserialization
        val cachedJson = com.example.domain.DailyFinancialNewsFeedEngine.serializeFeedToCacheJson(feed)
        val restored = com.example.domain.DailyFinancialNewsFeedEngine.deserializeFeedFromCacheJson(cachedJson)
        assertTrue(restored != null)
        assertEquals(feed.topic, restored!!.topic)
        assertEquals(feed.fetchedDateJalali, restored.fetchedDateJalali)
        assertEquals(feed.items.size, restored.items.size)
        assertEquals(feed.items[0].titleFa, restored.items[0].titleFa)
        assertEquals(feed.sources.size, restored.sources.size)
        assertTrue(restored.fromDailyCache)

        // 3. URL sanitization edge cases
        assertEquals("https://example.com/news", com.example.domain.DailyFinancialNewsFeedEngine.sanitizeHttpUrl("https://example.com/news"))
        assertEquals(null, com.example.domain.DailyFinancialNewsFeedEngine.sanitizeHttpUrl("javascript:void(0)"))
        assertEquals(null, com.example.domain.DailyFinancialNewsFeedEngine.sanitizeHttpUrl("file:///etc/passwd"))
        assertEquals(null, com.example.domain.DailyFinancialNewsFeedEngine.sanitizeHttpUrl("not a url"))
    }

    @Test
    fun verifyDebtSnowballVsAvalancheChartDatasetEngine() {
        val sampleDebts = listOf(
            com.example.domain.CalculatorDebtItem(
                id = "d_high_apr",
                name = "کارت اعتباری ۳۰٪",
                balanceToman = 60_000_000L,
                annualInterestRatePercent = 30.0,
                minimumPaymentToman = 2_500_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "d_small_low_apr",
                name = "وام کوچک ۶٪",
                balanceToman = 12_000_000L,
                annualInterestRatePercent = 6.0,
                minimumPaymentToman = 1_000_000L
            ),
            com.example.domain.CalculatorDebtItem(
                id = "d_mid",
                name = "تسهیلات ۱۸٪",
                balanceToman = 30_000_000L,
                annualInterestRatePercent = 18.0,
                minimumPaymentToman = 1_500_000L
            )
        )
        val report = com.example.domain.DebtStrategyCalculatorEngine.compareStrategies(
            debts = sampleDebts,
            extraMonthlyPaymentToman = 3_000_000L,
            startDateJalali = "1405/06/01"
        )

        val dataset = com.example.domain.DebtStrategyChartDataEngine.buildDataset(report)

        // 1. Aligned timeline covers 0..maxMonths inclusively
        assertEquals(dataset.maxMonths + 1, dataset.alignedSeries.size)
        assertEquals(102_000_000L, dataset.maxBalanceToman)

        // Month 0 starts at full balance & 0 cumulative interest
        val startPt = com.example.domain.DebtStrategyChartDataEngine.sampleAtMonth(dataset, 0)
        assertEquals(102_000_000L, startPt.avalancheBalanceToman)
        assertEquals(102_000_000L, startPt.snowballBalanceToman)
        assertEquals(102_000_000L, startPt.minimumOnlyBalanceToman)
        assertEquals(0L, startPt.avalancheCumulativeInterestToman)

        // Final month finishes with 0 remaining balance on accelerated methods and full cumulative interest
        val endPt = com.example.domain.DebtStrategyChartDataEngine.sampleAtMonth(dataset, dataset.maxMonths)
        assertEquals(0L, endPt.avalancheBalanceToman)
        assertEquals(0L, endPt.snowballBalanceToman)
        assertEquals(report.avalanche.totalInterestPaidToman, endPt.avalancheCumulativeInterestToman)
        assertEquals(report.snowball.totalInterestPaidToman, endPt.snowballCumulativeInterestToman)
        assertTrue(endPt.avalancheCumulativeInterestToman < endPt.snowballCumulativeInterestToman)
        assertTrue(endPt.avalancheInterestAdvantageOverSnowballAtMonthToman > 0L)

        // 2. Grouped BarChart metrics contain Minimum-Only, Snowball, and Avalanche with valid normalized [0..1] bars
        assertEquals(3, dataset.impactBars.size)
        val minBar = dataset.impactBars.first { it.id == "minimum_only" }
        val sbBar = dataset.impactBars.first { it.id == "snowball" }
        val avBar = dataset.impactBars.first { it.id == "avalanche" }

        assertEquals(1f, minBar.interestBarFraction, 0.001f)
        assertEquals(1f, minBar.monthsBarFraction, 0.001f)
        assertTrue(avBar.interestBarFraction < sbBar.interestBarFraction)
        assertTrue(sbBar.interestBarFraction < minBar.interestBarFraction)
        assertTrue(avBar.monthsToDebtFree < minBar.monthsToDebtFree)
        assertTrue(sbBar.monthsToDebtFree < minBar.monthsToDebtFree)
        assertTrue(dataset.avalancheInterestReductionPercent >= dataset.snowballInterestReductionPercent)
        assertTrue(dataset.avalancheVsSnowballInterestGapToman > 0L)
    }

    @Test
    fun verifyUpcomingLoanInstallmentWorkManagerScheduleEngine() {
        val today = "1405/06/10"
        val tz = java.util.TimeZone.getTimeZone("Asia/Tehran")
        // Compute epoch millis for today at 08:00 local time
        val (gy, gm, gd) = com.example.core.JalaliCalendarEngine.jalaliToGregorian(1405, 6, 10)
        val nowMillis = java.util.Calendar.getInstance(tz).apply {
            clear()
            set(java.util.Calendar.YEAR, gy)
            set(java.util.Calendar.MONTH, gm - 1)
            set(java.util.Calendar.DAY_OF_MONTH, gd)
            set(java.util.Calendar.HOUR_OF_DAY, 8)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val counterparties = listOf(
            com.example.data.CounterpartyEntity(id = 1L, name = "بانک ملی"),
            com.example.data.CounterpartyEntity(id = 2L, name = "فروشگاه اقساطی"),
            com.example.data.CounterpartyEntity(id = 3L, name = "دوست (طلب)")
        )
        val obligations = listOf(
            com.example.data.ObligationEntity(
                id = 10L,
                counterpartyId = 1L,
                title = "وام مسکن",
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                principalAmountToman = 100_000_000L,
                installmentCount = 12,
                firstDueDateJalali = "1405/01/01"
            ),
            com.example.data.ObligationEntity(
                id = 11L,
                counterpartyId = 2L,
                title = "قسط لپ‌تاپ",
                category = com.example.data.ObligationCategory.BNPL_PURCHASE.name,
                principalAmountToman = 30_000_000L,
                installmentCount = 6,
                firstDueDateJalali = "1405/03/01"
            ),
            com.example.data.ObligationEntity(
                id = 12L,
                counterpartyId = 3L,
                title = "طلب قرض‌الحسنه",
                category = com.example.data.ObligationCategory.PERSONAL_RECEIVABLE.name,
                principalAmountToman = 5_000_000L,
                installmentCount = 1,
                firstDueDateJalali = "1405/05/01"
            )
        )

        val installments = listOf(
            // 1. Overdue loan installment (-2 days)
            com.example.data.InstallmentEntity(
                id = 101L, obligationId = 10L, installmentNumber = 1,
                title = "قسط ۱ وام مسکن",
                dueDateJalali = "1405/06/08", amountToman = 4_500_000L,
                status = com.example.data.InstallmentStatus.OVERDUE.name
            ),
            // 2. Due today installment (0 days)
            com.example.data.InstallmentEntity(
                id = 102L, obligationId = 11L, installmentNumber = 2,
                title = "قسط ۲ لپ‌تاپ",
                dueDateJalali = "1405/06/10", amountToman = 2_000_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            // 3. Due soon (+2 days, within leadDays=3)
            com.example.data.InstallmentEntity(
                id = 103L, obligationId = 10L, installmentNumber = 2,
                title = "قسط ۲ وام مسکن",
                dueDateJalali = "1405/06/12", amountToman = 4_500_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            // 4. Future scheduled (+10 days -> trigger at +7 days = 1405/06/17 at 09:00)
            com.example.data.InstallmentEntity(
                id = 104L, obligationId = 10L, installmentNumber = 3,
                title = "قسط ۳ وام مسکن",
                dueDateJalali = "1405/06/20", amountToman = 4_500_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            // 5. Snoozed installment: originally overdue (1405/06/09), snoozed to 1405/06/18 -> SCHEDULED_FUTURE
            com.example.data.InstallmentEntity(
                id = 105L, obligationId = 11L, installmentNumber = 3,
                title = "قسط ۳ لپ‌تاپ",
                dueDateJalali = "1405/06/09", amountToman = 1_800_000L,
                status = com.example.data.InstallmentStatus.PENDING.name,
                snoozedUntilJalali = "1405/06/18"
            ),
            // 6. Paid installment -> must be excluded
            com.example.data.InstallmentEntity(
                id = 106L, obligationId = 10L, installmentNumber = 0,
                title = "قسط پرداخت‌شده",
                dueDateJalali = "1405/06/10", amountToman = 4_500_000L,
                paidAmountToman = 4_500_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            // 7. Receivable obligation installment -> must be excluded
            com.example.data.InstallmentEntity(
                id = 107L, obligationId = 12L, installmentNumber = 1,
                title = "طلب قرض‌الحسنه",
                dueDateJalali = "1405/06/11", amountToman = 5_000_000L,
                status = com.example.data.InstallmentStatus.PENDING.name
            )
        )

        val plan = com.example.domain.LoanInstallmentScheduleReminderEngine.buildSchedulePlan(
            installments = installments,
            obligations = obligations,
            counterparties = counterparties,
            todayJalali = today,
            leadDays = 3,
            reminderHour24 = 9,
            horizonDays = 45,
            nowEpochMillis = nowMillis,
            timeZone = tz
        )

        // Paid (106) and Receivable (107) excluded -> 5 active loan/installment items
        assertEquals(5, plan.allPlannedItems.size)
        assertTrue(plan.allPlannedItems.none { it.installmentId == 106L || it.installmentId == 107L })

        // Immediate items: Overdue (101), Due Today (102), Due Soon (103)
        assertEquals(3, plan.immediateItems.size)
        assertEquals(com.example.domain.LoanReminderUrgency.OVERDUE, plan.immediateItems[0].urgency)
        assertEquals(101L, plan.immediateItems[0].installmentId)
        assertEquals(0L, plan.immediateItems[0].initialDelayMillis)
        assertEquals(com.example.domain.LoanReminderUrgency.DUE_TODAY, plan.immediateItems[1].urgency)
        assertEquals(102L, plan.immediateItems[1].installmentId)
        assertEquals(com.example.domain.LoanReminderUrgency.DUE_SOON, plan.immediateItems[2].urgency)
        assertEquals(103L, plan.immediateItems[2].installmentId)

        // Future scheduled items: Snoozed (105, due 1405/06/18 -> trigger 1405/06/15) & Future (104, due 1405/06/20 -> trigger 1405/06/17)
        assertEquals(2, plan.futureScheduledItems.size)
        val snoozedItem = plan.futureScheduledItems[0]
        assertEquals(105L, snoozedItem.installmentId)
        assertEquals("1405/06/18", snoozedItem.dueDateJalali)
        assertEquals("1405/06/15", snoozedItem.reminderTriggerDateJalali)
        assertEquals(com.example.domain.LoanReminderUrgency.SCHEDULED_FUTURE, snoozedItem.urgency)
        assertTrue(snoozedItem.initialDelayMillis > 0L)

        val futureItem = plan.futureScheduledItems[1]
        assertEquals(104L, futureItem.installmentId)
        assertEquals("1405/06/17", futureItem.reminderTriggerDateJalali)
        // 7 days and 1 hour from 1405/06/10 08:00 to 1405/06/17 09:00 = (7*24 + 1) hours
        val expectedMillis = (7L * 24L + 1L) * 3_600_000L
        assertEquals(expectedMillis, futureItem.initialDelayMillis)
        assertEquals("loan_rem_104_1405/06/20_1405/06/10", futureItem.dedupKey)
        assertEquals(17_300_000L, plan.totalUpcomingAmountToman)

        // Verify WorkManager periodic & per-installment targeted request specifications
        val periodicReq = com.example.notification.UpcomingLoanPaymentWorkScheduler.buildPeriodicSweepWorkRequest()
        assertTrue(periodicReq.workSpec.constraints.requiresBatteryNotLow())
        assertTrue(periodicReq.workSpec.constraints.requiresStorageNotLow())
        assertEquals(androidx.work.BackoffPolicy.EXPONENTIAL, periodicReq.workSpec.backoffPolicy)
        assertTrue(periodicReq.tags.contains(com.example.notification.UpcomingLoanPaymentWorkScheduler.TAG_PERIODIC_LOAN_SWEEP))

        val targetedReq = com.example.notification.UpcomingLoanPaymentWorkScheduler.buildTargetedInstallmentWorkRequest(futureItem)
        assertEquals(expectedMillis, targetedReq.workSpec.initialDelay)
        assertEquals(
            104L,
            targetedReq.workSpec.input.getLong(
                com.example.notification.UpcomingLoanPaymentWorkScheduler.KEY_TARGET_INSTALLMENT_ID,
                -1L
            )
        )
        assertTrue(targetedReq.tags.contains(com.example.notification.UpcomingLoanPaymentWorkScheduler.TAG_SCHEDULED_LOAN_REMINDER))
        assertTrue(targetedReq.workSpec.constraints.requiresBatteryNotLow())
    }

    @Test
    fun verifyStandaloneLoanEmiCalculatorEngine() {
        // 1. Standard reducing-balance loan: 100,000,000 Toman at 12% APR for 12 months
        // Analytical EMI = 100_000_000 * 0.01 * (1.01^12) / (1.01^12 - 1) = 8,884,878.87 -> 8,884,879 Toman
        val standard = com.example.domain.LoanEmiCalculatorEngine.calculate(
            principalToman = 100_000_000L,
            annualInterestRatePercent = 12.0,
            durationMonths = 12,
            startDateJalali = "1405/06/01"
        )
        assertTrue(standard.isValid)
        assertEquals(8_884_879L, standard.monthlyEmiToman)
        assertEquals(12, standard.schedule.size)
        assertEquals(1, standard.yearlySummaries.size)
        // Exact principal conservation across all 12 installments with 0 remaining balance at payoff
        assertEquals(100_000_000L, standard.schedule.sumOf { it.principalComponentToman })
        assertEquals(0L, standard.schedule.last().closingBalanceToman)
        assertEquals(standard.principalToman + standard.totalInterestToman, standard.totalPayableToman)
        assertTrue(standard.totalInterestToman in 6_618_000L..6_619_000L)
        assertEquals("1406/06/01", standard.payoffDateJalali)

        // 2. Zero-interest (Qarz-al-Hasanah) loan: 24,000,000 Toman at 0% APR for 12 months
        val zeroInterest = com.example.domain.LoanEmiCalculatorEngine.calculate(
            principalToman = 24_000_000L,
            annualInterestRatePercent = 0.0,
            durationMonths = 12,
            startDateJalali = "1405/06/01"
        )
        assertEquals(2_000_000L, zeroInterest.monthlyEmiToman)
        assertEquals(0L, zeroInterest.totalInterestToman)
        assertEquals(24_000_000L, zeroInterest.totalPayableToman)
        assertEquals(100.0, zeroInterest.principalSharePercent, 0.001)
        assertEquals(0.0, zeroInterest.interestSharePercent, 0.001)
        assertEquals(24_000_000L, zeroInterest.schedule.sumOf { it.principalComponentToman })

        // 3. Multi-year loan: 100,000,000 Toman at 24% APR for 3 years (36 months)
        val monthsFromYears = com.example.domain.LoanEmiCalculatorEngine.toMonths(
            3,
            com.example.domain.EmiDurationUnit.YEARS
        )
        assertEquals(36, monthsFromYears)
        val multiYear = com.example.domain.LoanEmiCalculatorEngine.calculate(
            principalToman = 100_000_000L,
            annualInterestRatePercent = 24.0,
            durationMonths = monthsFromYears,
            startDateJalali = "1405/06/01"
        )
        assertEquals(36, multiYear.schedule.size)
        assertEquals(3, multiYear.yearlySummaries.size)
        assertEquals(100_000_000L, multiYear.schedule.sumOf { it.principalComponentToman })
        assertEquals(0L, multiYear.yearlySummaries.last().endingBalanceToman)
        // Interest share decreases year over year while principal repayment increases year over year
        assertTrue(multiYear.yearlySummaries[0].interestPaidToman > multiYear.yearlySummaries[1].interestPaidToman)
        assertTrue(multiYear.yearlySummaries[1].interestPaidToman > multiYear.yearlySummaries[2].interestPaidToman)
        assertTrue(multiYear.yearlySummaries[0].principalPaidToman < multiYear.yearlySummaries[2].principalPaidToman)

        // 4. Zero principal edge case returns clean safe zero result
        val empty = com.example.domain.LoanEmiCalculatorEngine.calculate(
            principalToman = 0L,
            annualInterestRatePercent = 18.0,
            durationMonths = 24,
            startDateJalali = "1405/06/01"
        )
        assertTrue(!empty.isValid)
        assertEquals(0L, empty.monthlyEmiToman)
        assertTrue(empty.schedule.isEmpty())
    }

    @Test
    fun verifyDebtPayoffGoalTrackingEngine() {
        val today = "1405/06/01"
        val counterparties = listOf(
            com.example.data.CounterpartyEntity(id = 1L, name = "بانک سامان"),
            com.example.data.CounterpartyEntity(id = 2L, name = "فروشگاه تکنو")
        )
        val obligations = listOf(
            // Debt 1: 40M total, 30M paid (75%) -> target in 120 days -> AHEAD_OF_SCHEDULE
            com.example.data.ObligationEntity(
                id = 10L,
                counterpartyId = 1L,
                title = "وام فوری",
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                principalAmountToman = 40_000_000L,
                installmentCount = 4,
                firstDueDateJalali = "1405/01/01"
            ),
            // Debt 2: 20M total, 0M paid (0%) -> target in the past (1405/05/15) -> PAST_TARGET_DATE
            com.example.data.ObligationEntity(
                id = 11L,
                counterpartyId = 2L,
                title = "قسط گوشی",
                category = com.example.data.ObligationCategory.BNPL_PURCHASE.name,
                principalAmountToman = 20_000_000L,
                installmentCount = 2,
                firstDueDateJalali = "1405/02/01"
            ),
            // Debt 3: 10M total, 10M paid (100%) -> CLEARED
            com.example.data.ObligationEntity(
                id = 12L,
                counterpartyId = 2L,
                title = "بدهی تصفیه‌شده",
                category = com.example.data.ObligationCategory.PERSONAL_DEBT.name,
                principalAmountToman = 10_000_000L,
                installmentCount = 1,
                firstDueDateJalali = "1405/03/01"
            ),
            // Debt 4: Active debt without a goal -> appears in availableDebtsWithoutGoal
            com.example.data.ObligationEntity(
                id = 13L,
                counterpartyId = 1L,
                title = "وام بدون هدف",
                category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                principalAmountToman = 15_000_000L,
                installmentCount = 3,
                firstDueDateJalali = "1405/05/01"
            )
        )
        val installments = listOf(
            // Debt 10: 3 paid (30M), 1 unpaid (10M due 1405/12/01)
            com.example.data.InstallmentEntity(
                id = 1L, obligationId = 10L, installmentNumber = 1, title = "قسط ۱",
                dueDateJalali = "1405/01/01", amountToman = 10_000_000L, paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            com.example.data.InstallmentEntity(
                id = 2L, obligationId = 10L, installmentNumber = 2, title = "قسط ۲",
                dueDateJalali = "1405/02/01", amountToman = 10_000_000L, paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            com.example.data.InstallmentEntity(
                id = 3L, obligationId = 10L, installmentNumber = 3, title = "قسط ۳",
                dueDateJalali = "1405/03/01", amountToman = 10_000_000L, paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            com.example.data.InstallmentEntity(
                id = 4L, obligationId = 10L, installmentNumber = 4, title = "قسط ۴",
                dueDateJalali = "1405/12/01", amountToman = 10_000_000L, paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            // Debt 11: 2 unpaid installments (20M remaining)
            com.example.data.InstallmentEntity(
                id = 5L, obligationId = 11L, installmentNumber = 1, title = "قسط ۱",
                dueDateJalali = "1405/05/01", amountToman = 10_000_000L, paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.OVERDUE.name
            ),
            com.example.data.InstallmentEntity(
                id = 6L, obligationId = 11L, installmentNumber = 2, title = "قسط ۲",
                dueDateJalali = "1405/06/01", amountToman = 10_000_000L, paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            ),
            // Debt 12: 1 paid installment (10M paid, 0 remaining)
            com.example.data.InstallmentEntity(
                id = 7L, obligationId = 12L, installmentNumber = 1, title = "قسط ۱",
                dueDateJalali = "1405/03/01", amountToman = 10_000_000L, paidAmountToman = 10_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name
            ),
            // Debt 13: 1 unpaid (15M remaining, no goal assigned yet)
            com.example.data.InstallmentEntity(
                id = 8L, obligationId = 13L, installmentNumber = 1, title = "قسط ۱",
                dueDateJalali = "1405/09/01", amountToman = 15_000_000L, paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            )
        )

        val goals = listOf(
            com.example.data.DebtPayoffGoalEntity(
                id = 100L,
                obligationId = 10L,
                targetPayoffDateJalali = "1405/10/01",
                createdAtJalali = "1405/01/01"
            ),
            com.example.data.DebtPayoffGoalEntity(
                id = 101L,
                obligationId = 11L,
                targetPayoffDateJalali = "1405/05/15",
                createdAtJalali = "1405/02/01"
            ),
            com.example.data.DebtPayoffGoalEntity(
                id = 102L,
                obligationId = 12L,
                targetPayoffDateJalali = "1405/08/01",
                createdAtJalali = "1405/03/01"
            )
        )

        val summary = com.example.domain.DebtPayoffGoalEngine.buildSummary(
            goals = goals,
            obligations = obligations,
            installments = installments,
            counterparties = counterparties,
            subRecords = emptyList(),
            todayJalali = today
        )

        assertEquals(3, summary.goals.size)
        // Sorted by urgency: PAST_TARGET_DATE (11) -> AHEAD_OF_SCHEDULE (10) -> CLEARED (12)
        val overdueGoal = summary.goals[0]
        assertEquals(11L, overdueGoal.obligationId)
        assertEquals(com.example.domain.DebtPayoffGoalPaceStatus.PAST_TARGET_DATE, overdueGoal.paceStatus)
        assertEquals(0, overdueGoal.progressPercent)
        assertEquals(20_000_000L, overdueGoal.requiredMonthlyPayoffToman)
        assertTrue(overdueGoal.daysRemaining < 0)

        val aheadGoal = summary.goals[1]
        assertEquals(10L, aheadGoal.obligationId)
        assertEquals(com.example.domain.DebtPayoffGoalPaceStatus.AHEAD_OF_SCHEDULE, aheadGoal.paceStatus)
        assertEquals(75, aheadGoal.progressPercent)
        assertEquals(0.75f, aheadGoal.progressFraction, 0.001f)
        assertTrue(aheadGoal.daysSavedVsSchedule >= 55) // 1405/10/01 vs natural 1405/12/01 (~60 days saved)
        assertTrue(aheadGoal.requiredMonthlyPayoffToman in 2_400_000L..2_600_000L)

        val clearedGoal = summary.goals[2]
        assertEquals(12L, clearedGoal.obligationId)
        assertEquals(com.example.domain.DebtPayoffGoalPaceStatus.CLEARED, clearedGoal.paceStatus)
        assertEquals(100, clearedGoal.progressPercent)
        assertEquals(0L, clearedGoal.requiredMonthlyPayoffToman)

        // Portfolio rollup: 70M total targeted, 40M paid -> 57%
        assertEquals(70_000_000L, summary.totalTargetedDebtToman)
        assertEquals(40_000_000L, summary.totalPaidTowardGoalsToman)
        assertEquals(30_000_000L, summary.totalRemainingTowardGoalsToman)
        assertEquals(57, summary.overallProgressPercent)
        assertEquals(1, summary.clearedGoalsCount)
        assertEquals(1, summary.onTrackOrAheadCount)
        assertEquals(1, summary.needsAttentionCount)

        // Unassigned active debt candidate
        assertEquals(1, summary.availableDebtsWithoutGoal.size)
        assertEquals(13L, summary.availableDebtsWithoutGoal.first().obligationId)
    }

    @Test
    fun verifySimpleOfflineCurrencyConverterEngine() {
        val manualRates = mapOf(
            com.example.domain.ForeignDebtCurrency.USD to 80_000L,
            com.example.domain.ForeignDebtCurrency.EUR to 100_000L
        )
        val customCurrencies = listOf(
            com.example.domain.CustomOfflineCurrency(
                code = "CHF",
                nameFa = "فرانک سوئیس",
                symbol = "Fr",
                rateToToman = 90_000.0
            )
        )

        val catalog = com.example.domain.SimpleOfflineCurrencyConverterEngine.buildCurrencyCatalog(
            manualRates = manualRates,
            customCurrencies = customCurrencies
        )
        assertTrue(catalog.any { it.isBaseToman && it.code == "TOMAN" })
        assertTrue(catalog.any { it.isCustom && it.code == "CHF" && it.rateToToman == 90_000.0 })

        // 1. USD -> TOMAN (100 USD * 80,000 = 8,000,000 Toman)
        val usdToToman = com.example.domain.SimpleOfflineCurrencyConverterEngine.convert(
            amount = 100.0,
            fromCode = "USD",
            toCode = "TOMAN",
            catalog = catalog
        )
        assertEquals(8_000_000.0, usdToToman.convertedAmount, 0.01)
        assertEquals(8_000_000L, usdToToman.equivalentToman)

        // 2. TOMAN -> USD (8,000,000 / 80,000 = 100 USD)
        val tomanToUsd = com.example.domain.SimpleOfflineCurrencyConverterEngine.convert(
            amount = 8_000_000.0,
            fromCode = "TOMAN",
            toCode = "USD",
            catalog = catalog
        )
        assertEquals(100.0, tomanToUsd.convertedAmount, 0.001)

        // 3. Cross-currency conversion: 200 EUR -> USD (200 * 100,000 / 80,000 = 250 USD)
        val eurToUsd = com.example.domain.SimpleOfflineCurrencyConverterEngine.convert(
            amount = 200.0,
            fromCode = "EUR",
            toCode = "USD",
            catalog = catalog
        )
        assertEquals(250.0, eurToUsd.convertedAmount, 0.001)
        assertEquals(1.25, eurToUsd.effectiveUnitRate, 0.001)

        // 4. Custom currency conversion: 100 CHF -> EUR (100 * 90,000 / 100,000 = 90 EUR)
        val chfToEur = com.example.domain.SimpleOfflineCurrencyConverterEngine.convert(
            amount = 100.0,
            fromCode = "CHF",
            toCode = "EUR",
            catalog = catalog
        )
        assertEquals(90.0, chfToEur.convertedAmount, 0.001)

        // 5. Multi-currency debt valuation with custom rate FX variance
        val debts = listOf(
            com.example.domain.OfflineMultiCurrencyDebtItem(
                id = 1L,
                title = "قرض دلاری",
                currencyCode = "USD",
                foreignAmount = 500.0,
                entryRateToToman = 70_000.0 // Entry: 35M, Current @80k: 40M -> +5M FX variance
            ),
            com.example.domain.OfflineMultiCurrencyDebtItem(
                id = 2L,
                title = "بدهی فرانک",
                currencyCode = "CHF",
                foreignAmount = 100.0,
                entryRateToToman = 90_000.0 // Entry: 9M, Current: 9M -> 0 variance
            )
        )
        val summary = com.example.domain.SimpleOfflineCurrencyConverterEngine.evaluateMultiCurrencyDebts(
            debts = debts,
            catalog = catalog,
            domesticRemainingDebtToman = 10_000_000L
        )
        assertEquals(49_000_000L, summary.totalForeignDebtToman)
        assertEquals(5_000_000L, summary.totalFxVarianceToman)
        assertEquals(59_000_000L, summary.combinedTotalDebtToman)

        // 6. Round-trip serialization for custom currencies & multi-currency debts
        val serCurr = com.example.domain.SimpleOfflineCurrencyConverterEngine.serializeCustomCurrencies(customCurrencies)
        val deserCurr = com.example.domain.SimpleOfflineCurrencyConverterEngine.deserializeCustomCurrencies(serCurr)
        assertEquals(1, deserCurr.size)
        assertEquals("CHF", deserCurr.first().code)
        assertEquals(90_000.0, deserCurr.first().rateToToman, 0.001)

        val serDebts = com.example.domain.SimpleOfflineCurrencyConverterEngine.serializeDebts(debts)
        val deserDebts = com.example.domain.SimpleOfflineCurrencyConverterEngine.deserializeDebts(serDebts)
        assertEquals(2, deserDebts.size)
        assertEquals("USD", deserDebts[0].currencyCode)
        assertEquals(500.0, deserDebts[0].foreignAmount, 0.001)
    }

    @Test
    fun verifyFullFinancialDataJsonAndCsvBackupExportEngine() {
        val snapshot = com.example.export.FinancialBackupSnapshot(
            counterparties = listOf(
                com.example.data.CounterpartyEntity(id = 1L, name = "بانک \"ملی\", مرکزی")
            ),
            obligations = listOf(
                com.example.data.ObligationEntity(
                    id = 10L,
                    counterpartyId = 1L,
                    title = "وام مسکن",
                    category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
                    principalAmountToman = 100_000_000L,
                    installmentCount = 2,
                    firstDueDateJalali = "1405/06/01"
                )
            ),
            installments = listOf(
                com.example.data.InstallmentEntity(
                    id = 101L,
                    obligationId = 10L,
                    installmentNumber = 1,
                    title = "قسط ۱",
                    dueDateJalali = "1405/06/01",
                    amountToman = 50_000_000L,
                    paidAmountToman = 50_000_000L,
                    status = com.example.data.InstallmentStatus.PAID.name
                ),
                com.example.data.InstallmentEntity(
                    id = 102L,
                    obligationId = 10L,
                    installmentNumber = 2,
                    title = "قسط ۲",
                    dueDateJalali = "1405/07/01",
                    amountToman = 50_000_000L,
                    paidAmountToman = 0L,
                    status = com.example.data.InstallmentStatus.PENDING.name,
                    note = "=SUM(A1:A2) test"
                )
            ),
            subRecords = listOf(
                com.example.data.LedgerSubRecordEntity(
                    id = 201L,
                    obligationId = 10L,
                    title = "واریز جزئی",
                    dateJalali = "1405/06/02",
                    amountToman = 5_000_000L,
                    recordType = com.example.data.SubRecordType.PAYMENT.name
                )
            ),
            budgetCategories = listOf(
                com.example.data.BudgetCategoryEntity(
                    id = 301L,
                    name = "خوراک",
                    yearMonthJalali = "1405/06",
                    monthlyLimitToman = 12_000_000L,
                    actualSpentToman = 6_000_000L
                )
            ),
            savingsGoals = listOf(
                com.example.data.SavingsGoalEntity(
                    id = 401L,
                    title = "صندوق اضطراری",
                    targetAmountToman = 50_000_000L,
                    savedAmountToman = 20_000_000L,
                    targetDateJalali = "1406/01/01"
                )
            ),
            debtPayoffGoals = listOf(
                com.example.data.DebtPayoffGoalEntity(
                    id = 501L,
                    obligationId = 10L,
                    targetPayoffDateJalali = "1405/09/01",
                    monthlyCommitmentToman = 18_000_000L
                )
            ),
            recurringBills = listOf(
                com.example.data.RecurringBillEntity(
                    id = 601L,
                    title = "اجاره خانه",
                    amountToman = 15_000_000L,
                    dueDayOfMonth = 1
                )
            ),
            events = listOf(
                com.example.data.EventEntity(
                    id = 701L,
                    title = "سررسید قسط ۲",
                    dateJalali = "1405/07/01",
                    amountToman = 50_000_000L
                )
            ),
            exportedAtJalali = "1405/06/15"
        )

        // 1. Stats match exact sum across all 9 datasets (1+1+2+1+1+1+1+1+1 = 10)
        val stats = com.example.export.FullFinancialDataBackupExportEngine.computeStats(snapshot)
        assertEquals(10, stats.totalRecordsCount)
        assertEquals(2, stats.paymentScheduleRowsCount)

        // 2. JSON artifact contains valid escaped strings and all 9 top-level collections
        val jsonArtifact = com.example.export.FullFinancialDataBackupExportEngine.buildArtifact(
            snapshot,
            com.example.export.BackupExportFormat.JSON
        )
        assertEquals("tarazino_financial_backup_1405-06-15.json", jsonArtifact.fileName)
        assertEquals("application/json", jsonArtifact.mimeType)
        assertEquals(10, jsonArtifact.recordCount)
        assertTrue(jsonArtifact.content.startsWith("{"))
        assertTrue(jsonArtifact.content.trimEnd().endsWith("}"))
        assertTrue(jsonArtifact.content.contains("\"schemaVersion\": 6"))
        assertTrue(jsonArtifact.content.contains("\"paymentSchedules\": ["))
        assertTrue(jsonArtifact.content.contains("\"debtPayoffGoals\": ["))
        assertTrue(jsonArtifact.content.contains("\"recurringBills\": ["))
        assertTrue(jsonArtifact.content.contains("\"totalRemainingScheduledDebtToman\": 50000000"))
        // Double quotes inside counterparty name are properly JSON-escaped
        assertTrue(jsonArtifact.content.contains("بانک \\\"ملی\\\", مرکزی"))

        // 3. Unified CSV artifact starts with UTF-8 BOM, includes all 10 records + header = 11 lines, and neutralizes formula injection
        val csvAll = com.example.export.FullFinancialDataBackupExportEngine.buildArtifact(
            snapshot,
            com.example.export.BackupExportFormat.CSV_ALL_DATA
        )
        assertTrue(csvAll.content.startsWith("\uFEFF"))
        assertEquals("text/csv", csvAll.mimeType)
        val allLines = csvAll.content.removePrefix("\uFEFF").trimEnd().lines()
        assertEquals(11, allLines.size)
        assertTrue(csvAll.content.contains("PAYMENT_SCHEDULE"))
        assertTrue(csvAll.content.contains("DEBT_PAYOFF_GOAL"))
        // Leading '=' in note is neutralized with leading apostrophe
        assertTrue(csvAll.content.contains("'=SUM(A1:A2) test"))

        // 4. Dedicated Payment Schedules CSV contains exact header + 2 sorted installment rows
        val csvSchedules = com.example.export.FullFinancialDataBackupExportEngine.buildArtifact(
            snapshot,
            com.example.export.BackupExportFormat.CSV_PAYMENT_SCHEDULES
        )
        assertEquals("tarazino_payment_schedules_1405-06-15.csv", csvSchedules.fileName)
        assertEquals(2, csvSchedules.recordCount)
        val schedLines = csvSchedules.content.removePrefix("\uFEFF").trimEnd().lines()
        assertEquals(3, schedLines.size)
        assertTrue(schedLines[0].startsWith("InstallmentId,ObligationId,ObligationTitle"))
        assertTrue(schedLines[1].contains("1405/06/01"))
        assertTrue(schedLines[2].contains("1405/07/01"))
    }

    @Test
    fun verifyNetWorthHistoricalTrackerEngine() {
        val snapshots = listOf(
            com.example.data.NetWorthSnapshotEntity(
                id = 1L,
                yearMonthJalali = "1405/02",
                cashAndBankToman = 10_000_000L,
                investmentsAndGoldToman = 5_000_000L,
                propertyAndOtherAssetsToman = 0L,
                extraLiabilitiesToman = 2_000_000L
            ),
            com.example.data.NetWorthSnapshotEntity(
                id = 2L,
                yearMonthJalali = "1405/05",
                cashAndBankToman = 40_000_000L,
                investmentsAndGoldToman = 30_000_000L,
                propertyAndOtherAssetsToman = 20_000_000L,
                extraLiabilitiesToman = 1_000_000L
            )
        )

        val debtOb = com.example.data.ObligationEntity(
            id = 50L,
            counterpartyId = 1L,
            title = "وام مسکن نمونه",
            category = com.example.data.ObligationCategory.INSTALLMENT_LOAN.name,
            scheduleMode = com.example.data.ScheduleMode.AUTO_SCHEDULE.name,
            principalAmountToman = 60_000_000L,
            firstDueDateJalali = "1405/01/15",
            createdAtJalali = "1405/01/01"
        )
        val receivableOb = com.example.data.ObligationEntity(
            id = 51L,
            counterpartyId = 2L,
            title = "طلب قرض‌الحسنه",
            category = com.example.data.ObligationCategory.PERSONAL_RECEIVABLE.name,
            scheduleMode = com.example.data.ScheduleMode.RUNNING_LEDGER.name,
            principalAmountToman = 12_000_000L,
            firstDueDateJalali = "1405/02/10",
            createdAtJalali = "1405/02/01"
        )

        val installments = listOf(
            com.example.data.InstallmentEntity(
                id = 501L,
                obligationId = 50L,
                installmentNumber = 1,
                title = "قسط ۱",
                dueDateJalali = "1405/02/15",
                amountToman = 20_000_000L,
                paidAmountToman = 20_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name,
                paidDateJalali = "1405/02/20"
            ),
            com.example.data.InstallmentEntity(
                id = 502L,
                obligationId = 50L,
                installmentNumber = 2,
                title = "قسط ۲",
                dueDateJalali = "1405/04/15",
                amountToman = 20_000_000L,
                paidAmountToman = 20_000_000L,
                status = com.example.data.InstallmentStatus.PAID.name,
                paidDateJalali = "1405/04/18"
            ),
            com.example.data.InstallmentEntity(
                id = 503L,
                obligationId = 50L,
                installmentNumber = 3,
                title = "قسط ۳",
                dueDateJalali = "1405/07/15",
                amountToman = 20_000_000L,
                paidAmountToman = 0L,
                status = com.example.data.InstallmentStatus.PENDING.name
            )
        )

        val savingsGoals = listOf(
            com.example.data.SavingsGoalEntity(
                id = 90L,
                title = "صندوق اضطراری",
                targetAmountToman = 30_000_000L,
                savedAmountToman = 10_000_000L,
                createdAtJalali = "1405/01/01"
            )
        )

        val report = com.example.domain.NetWorthTrackerEngine.buildHistoricalReport(
            snapshots = snapshots,
            obligations = listOf(debtOb, receivableOb),
            installments = installments,
            subRecords = emptyList(),
            savingsGoals = savingsGoals,
            range = com.example.domain.NetWorthTimeRange.SIX_MONTHS,
            todayJalali = "1405/06/15"
        )

        // 1. 6-month Jalali window ends at 1405/06
        assertEquals(6, report.points.size)
        assertEquals("1405/01", report.points.first().yearMonthJalali)
        assertEquals("1405/06", report.points.last().yearMonthJalali)
        assertEquals(2, report.explicitSnapshotsCount)

        // 2. Month 1 (1405/01): no snapshot yet, full 60M loan unpaid => negative Net Worth
        val m1 = report.points[0]
        assertEquals(60_000_000L, m1.totalLiabilitiesToman)
        assertTrue(m1.netWorthToman < 0L)
        assertTrue(report.chartMinValueToman < 0L)

        // 3. Month 2 (1405/02): 15M manual assets + 12M receivable + savings vs 40M remaining loan + 2M extra = 42M liabilities
        val m2 = report.points[1]
        assertTrue(m2.hasExplicitSnapshot)
        assertEquals(15_000_000L, m2.manualAssetsToman)
        assertEquals(12_000_000L, m2.receivablesAssetToman)
        assertEquals(42_000_000L, m2.totalLiabilitiesToman)

        // 4. Month 6 (1405/06): 90M snapshot carried forward from 1405/05 + 10M savings + 12M receivable = 112M assets vs 21M liabilities => +91M Net Worth
        val m6 = report.points.last()
        assertTrue(!m6.hasExplicitSnapshot)
        assertEquals(90_000_000L, m6.manualAssetsToman)
        assertEquals(10_000_000L, m6.savingsGoalsAssetToman)
        assertEquals(12_000_000L, m6.receivablesAssetToman)
        assertEquals(112_000_000L, m6.totalAssetsToman)
        assertEquals(21_000_000L, m6.totalLiabilitiesToman)
        assertEquals(91_000_000L, m6.netWorthToman)
        assertEquals(91_000_000L, report.latestNetWorthToman)
        assertTrue(report.periodNetWorthChangeToman > 0L)
        assertEquals(19, report.debtToAssetRatioPercent)
    }
}










