package com.example.ui.animation

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI

/**
 * Binds any screen or navigation state [targetState] to a shared [ScreenNavigationChannel] inside
 * [AnimationController], automatically triggering a low-stiffness medium-bouncy spring transition
 * whenever [targetState] changes.
 */
@Composable
fun <T> AnimationController.rememberScreenNavigationTransition(
    targetState: T,
    channelKey: String,
    directionResolver: (previous: T, current: T) -> Int = { _, _ -> -1 }
): ScreenNavigationChannel {
    val channel = remember(this, channelKey) {
        acquireNavigationChannel(channelKey = channelKey, initialValue = 1f)
    }
    var previousState by remember(channelKey) { mutableStateOf(targetState) }

    LaunchedEffect(targetState, this, channelKey) {
        if (targetState != previousState) {
            val dir = directionResolver(previousState, targetState)
            previousState = targetState
            triggerScreenTransition(
                channelKey = channelKey,
                direction = dir,
                snapFrom = 0f,
                targetValue = 1f
            )
        }
    }
    return channel
}

/**
 * Applies a pure GPU-layer screen/navigation transition driven by [ScreenNavigationChannel].
 * Reads [ScreenNavigationChannel.progress] strictly inside [graphicsLayer] so screen bodies never
 * recompose during navigation animations.
 */
fun Modifier.controllerScreenTransitionLayer(
    channel: ScreenNavigationChannel,
    slideOffsetPx: Float = 36f,
    minAlpha: Float = 0f,
    minScale: Float = 0.97f
): Modifier = this.graphicsLayer {
    val p = channel.progress.value
    alpha = (minAlpha + (1f - minAlpha) * p).coerceIn(0f, 1f)
    translationX = (1f - p) * slideOffsetPx * channel.slideDirection
    val s = minScale + ((1f - minScale) * p)
    scaleX = s
    scaleY = s
}

/**
 * Applies a pure GPU-layer vertical entrance/exit transition for full-screen overlays and modals.
 */
fun Modifier.controllerOverlayTransitionLayer(
    progressAnim: Animatable<Float, AnimationVector1D>,
    slideOffsetPx: Float = 44f,
    minScale: Float = 0.965f
): Modifier = this.graphicsLayer {
    val p = progressAnim.value.coerceIn(0f, 1.08f)
    alpha = p.coerceIn(0f, 1f)
    translationY = (1f - p) * slideOffsetPx
    val s = minScale + ((1f - minScale) * p)
    scaleX = s
    scaleY = s
}

/**
 * Applies standardized [AnimationController] spring physics
 * (`stiffness = Spring.StiffnessLow`, `dampingRatio = Spring.DampingRatioMediumBouncy`)
 * to `LazyColumn` / `LazyRow` item placement, appearance, and disappearance animations.
 */
fun LazyItemScope.standardAnimateItem(
    controller: AnimationController,
    modifier: Modifier = Modifier
): Modifier = modifier.animateItem(
    fadeInSpec = controller.floatSpringSpec,
    placementSpec = controller.intOffsetSpringSpec,
    fadeOutSpec = controller.floatSpringSpec
)

/**
 * App-wide CompositionLocal exposing the single shared [AnimationController].
 */
val LocalAnimationController = staticCompositionLocalOf { AnimationController() }

/**
 * Creates and binds a lifecycle-aware [AnimationController] to the current Android Activity/View.
 *
 * - Automatically detects system animator duration scale (`Settings.Global.ANIMATOR_DURATION_SCALE == 0f`)
 *   to honor accessibility "Remove animations" and battery-saver preferences.
 * - Pauses the single shared ambient ticker whenever the Activity is paused/stopped (`ON_PAUSE`),
 *   preventing idle Choreographer callbacks from burning CPU/battery in the background.
 */
@Composable
fun rememberAnimationController(
    maxConcurrentSprings: Int = AnimationController.DEFAULT_MAX_CONCURRENT_SPRINGS
): AnimationController {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val initialReduced = remember(context, view.isInEditMode) {
        if (view.isInEditMode) {
            false
        } else {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            }.getOrDefault(false)
        }
    }

    val controller = remember(maxConcurrentSprings) {
        AnimationController(
            maxConcurrentSprings = maxConcurrentSprings,
            initialReducedMotion = initialReduced
        )
    }

    DisposableEffect(lifecycleOwner, controller, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    controller.isForegroundActive = true
                    if (!view.isInEditMode) {
                        controller.isReducedMotion = runCatching {
                            Settings.Global.getFloat(
                                context.contentResolver,
                                Settings.Global.ANIMATOR_DURATION_SCALE,
                                1f
                            ) == 0f
                        }.getOrDefault(false)
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    controller.isForegroundActive = false
                }
                else -> Unit
            }
        }
        val trimListener: (com.example.core.HeapSnapshot, Int?) -> Unit = { _, _ ->
            controller.trimIdleChannels()
        }
        com.example.core.MemoryMonitor.registerTrimListener(trimListener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            com.example.core.MemoryMonitor.unregisterTrimListener(trimListener)
        }
    }

    // Single shared ambient clock — active ONLY when foregrounded and animations are enabled.
    val staticZero = remember { mutableFloatStateOf(0f) }
    if (controller.isForegroundActive && !controller.isReducedMotion) {
        val masterAmbient = rememberInfiniteTransition(label = "TarazinoMasterAmbientClock")
        val pulseState = masterAmbient.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "MasterPulse"
        )
        val haloState = masterAmbient.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "MasterHaloDegrees"
        )
        val waveState = masterAmbient.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "MasterWavePhase"
        )
        controller.pulseSource = pulseState
        controller.haloDegreesSource = haloState
        controller.wavePhaseSource = waveState
    } else {
        controller.pulseSource = staticZero
        controller.haloDegreesSource = staticZero
        controller.wavePhaseSource = staticZero
    }

    return controller
}
