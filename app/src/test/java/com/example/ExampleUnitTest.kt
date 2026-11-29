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
}
