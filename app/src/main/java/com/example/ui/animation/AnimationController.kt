package com.example.ui.animation

import android.provider.Settings
import androidx.compose.animation.Animatable as ColorAnimatable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI

/**
 * Priority tiers used by [AnimationController] to prevent CPU spikes on lower-end devices.
 *
 * - [PRIMARY]: Screen navigation, modal/dialog entrances, drill-down transitions, theme crossfades,
 *   and direct user gesture feedback. Always animates with low-stiffness bouncy spring physics
 *   unless system reduced-motion is enabled.
 * - [SECONDARY]: Decorative reveals, list card tint morphs, and ambient accent shifts. Snaps
 *   directly to target values if the concurrent spring budget is saturated, keeping frame pacing
 *   smooth on entry-level CPUs (e.g. Helio/Snapdragon 4xx/6xx on Xiaomi/Redmi devices).
 */
enum class AnimationPriority {
    PRIMARY,
    SECONDARY
}

/**
 * Reusable screen/navigation transition channel managed by [AnimationController].
 *
 * Read [progress.value] and [slideDirection] strictly inside [graphicsLayer] or draw-phase
 * scopes to guarantee zero recomposition overhead during transitions.
 */
@Stable
class ScreenNavigationChannel internal constructor(
    val channelKey: String,
    val progress: Animatable<Float, AnimationVector1D>
) {
    var slideDirection: Float by mutableFloatStateOf(-1f)
        internal set
}

/**
 * Central, shared animation coordinator for Tarazino.
 *
 * Responsibilities:
 * 1. **Unified Spring Physics**: Provides cached, zero-allocation [SpringSpec] instances configured
 *    strictly with `stiffness = Spring.StiffnessLow` and `dampingRatio = Spring.DampingRatioMediumBouncy`,
 *    with explicit `visibilityThreshold` cutoffs to eliminate tail-frame CPU work.
 * 2. **Screen & Navigation Transition Coordination**: Pools named [ScreenNavigationChannel] and
 *    [Animatable] instances across tabs, hierarchical drill-downs, wizard steps, modals, and
 *    full-screen overlays so navigation never churns animation objects or spawns competing springs.
 * 3. **Concurrency Budgeting**: Tracks live running [Animatable] coroutines via [activeSpringCount]
 *    and gracefully snaps [AnimationPriority.SECONDARY] animations when [maxConcurrentSprings] is
 *    reached so tab switches or dense screens never cause CPU spikes.
 * 4. **Single Lifecycle-Aware Ambient Clock**: Consolidates pulse, halo rotation, and wave phase
 *    into one shared foreground-only ticker that pauses automatically on `ON_PAUSE`/`ON_STOP`.
 */
@Stable
class AnimationController(
    val maxConcurrentSprings: Int = DEFAULT_MAX_CONCURRENT_SPRINGS,
    initialReducedMotion: Boolean = false
) {
    private val activeCounter = AtomicInteger(0)
    private val _activeSpringCount = MutableStateFlow(0)
    val activeSpringCount: StateFlow<Int> = _activeSpringCount.asStateFlow()

    private val floatChannels = ConcurrentHashMap<String, Animatable<Float, AnimationVector1D>>()
    private val navigationChannels = ConcurrentHashMap<String, ScreenNavigationChannel>()

    var isReducedMotion: Boolean by mutableStateOf(initialReducedMotion)
        internal set

    var isForegroundActive: Boolean by mutableStateOf(true)
        internal set

    // Shared draw-phase ambient clock states updated by rememberAnimationController()
    // Read strictly inside drawBehind / drawWithCache / graphicsLayer / offset lambdas!
    internal var pulseSource: State<Float> = mutableFloatStateOf(0f)
    internal var haloDegreesSource: State<Float> = mutableFloatStateOf(0f)
    internal var wavePhaseSource: State<Float> = mutableFloatStateOf(0f)

    val sharedPulseProgress: State<Float>
        get() = pulseSource

    val sharedHaloDegrees: State<Float>
        get() = haloDegreesSource

    val sharedWavePhase: State<Float>
        get() = wavePhaseSource

    val floatSpringSpec: SpringSpec<Float> = PrimaryFloatSpring
    val colorSpringSpec: SpringSpec<Color> = PrimaryColorSpring
    val intOffsetSpringSpec: SpringSpec<IntOffset> = PrimaryIntOffsetSpring
    val intSizeSpringSpec: SpringSpec<IntSize> = PrimaryIntSizeSpring
    val dpSpringSpec: SpringSpec<Dp> = PrimaryDpSpring

    /**
     * Returns true if a spring animation of [priority] should run physics frames right now,
     * or false if it should snap immediately to save CPU cycles.
     */
    fun shouldAnimate(priority: AnimationPriority = AnimationPriority.PRIMARY): Boolean {
        if (isReducedMotion || !isForegroundActive) return false
        if (priority == AnimationPriority.PRIMARY) return true
        return activeCounter.get() < maxConcurrentSprings
    }

    /**
     * Acquires or creates a shared named [Animatable] float channel managed by this controller.
     * Reusing channels prevents repeated allocations during screen/tab/drill-down transitions.
     */
    fun acquireFloatChannel(
        channelKey: String,
        initialValue: Float = 1f,
        visibilityThreshold: Float = 0.005f
    ): Animatable<Float, AnimationVector1D> {
        return floatChannels.getOrPut(channelKey) {
            Animatable(initialValue, visibilityThreshold = visibilityThreshold)
        }
    }

    /**
     * Acquires or reuses a named [ScreenNavigationChannel] for screen-level tab switches,
     * hierarchical drill-downs, wizard steps, or section transitions.
     */
    fun acquireNavigationChannel(
        channelKey: String,
        initialValue: Float = 1f
    ): ScreenNavigationChannel {
        return navigationChannels.getOrPut(channelKey) {
            ScreenNavigationChannel(
                channelKey = channelKey,
                progress = acquireFloatChannel(channelKey, initialValue = initialValue)
            )
        }
    }

    /**
     * Acquires or reuses a shared selection progress channel (`0f` unselected, `1f` selected)
     * for bottom navigation dock items and top-level segmented navigation controls.
     */
    fun acquireTabSelectionChannel(
        tabKey: String,
        initialSelected: Boolean
    ): Animatable<Float, AnimationVector1D> {
        return acquireFloatChannel(
            channelKey = "tab_sel_$tabKey",
            initialValue = if (initialSelected) 1f else 0f
        )
    }

    /**
     * Releases a named channel when its owning feature is permanently disposed.
     */
    fun releaseFloatChannel(channelKey: String) {
        floatChannels.remove(channelKey)
        navigationChannels.remove(channelKey)
    }

    /**
     * Drops non-core idle animation channels when Android reports memory pressure or
     * [com.example.core.MemoryMonitor] detects critical heap usage. Returns the count removed.
     */
    fun trimIdleChannels(): Int {
        var removed = 0
        val floatIter = floatChannels.entries.iterator()
        while (floatIter.hasNext()) {
            val (key, anim) = floatIter.next()
            if (key !in CORE_PERSISTENT_CHANNELS && !anim.isRunning) {
                floatIter.remove()
                navigationChannels.remove(key)
                removed++
            }
        }
        return removed
    }

    /**
     * Number of pooled animation channels currently retained in memory.
     */
    fun pooledChannelCount(): Int = floatChannels.size

    /**
     * Runs a screen-level navigation transition on the shared [ScreenNavigationChannel] using
     * `spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioMediumBouncy)`.
     */
    suspend fun triggerScreenTransition(
        channelKey: String,
        direction: Int = -1,
        snapFrom: Float = 0f,
        targetValue: Float = 1f
    ) {
        val channel = acquireNavigationChannel(channelKey, initialValue = targetValue)
        channel.slideDirection = if (direction >= 0) 1f else -1f
        animateFloat(
            animatable = channel.progress,
            targetValue = targetValue,
            priority = AnimationPriority.PRIMARY,
            springSpec = floatSpringSpec,
            snapFrom = snapFrom
        )
    }

    /**
     * Drives a full-screen overlay or conditional screen banner (`0f <-> 1f`) on a shared channel
     * using `spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioMediumBouncy)`.
     */
    suspend fun animateOverlayTransition(
        channelKey: String,
        visible: Boolean
    ) {
        val anim = acquireFloatChannel(
            channelKey = channelKey,
            initialValue = if (visible) 1f else 0f
        )
        animateFloat(
            animatable = anim,
            targetValue = if (visible) 1f else 0f,
            priority = AnimationPriority.PRIMARY,
            springSpec = floatSpringSpec
        )
    }

    /**
     * Drives a modal/dialog entrance (`0f -> 1f`) on a shared controller channel.
     */
    suspend fun animateModalEntrance(
        channelKey: String = CHANNEL_DIALOG_ENTRANCE
    ) {
        val anim = acquireFloatChannel(channelKey = channelKey, initialValue = 0f)
        animateFloat(
            animatable = anim,
            targetValue = 1f,
            priority = AnimationPriority.PRIMARY,
            springSpec = floatSpringSpec,
            snapFrom = 0f
        )
    }

    /**
     * Executes a budgeted [Animatable.animateTo] float transition using the unified low-stiffness
     * medium-bouncy spring physics. Automatically snaps when reduced motion is active or when
     * secondary budget is saturated, and guarantees [activeSpringCount] is released on cancellation.
     */
    suspend fun animateFloat(
        animatable: Animatable<Float, AnimationVector1D>,
        targetValue: Float,
        priority: AnimationPriority = AnimationPriority.PRIMARY,
        springSpec: SpringSpec<Float> = floatSpringSpec,
        snapFrom: Float? = null
    ) {
        if (!shouldAnimate(priority)) {
            animatable.snapTo(targetValue)
            return
        }
        val currentActive = activeCounter.incrementAndGet()
        _activeSpringCount.value = currentActive
        try {
            if (snapFrom != null) {
                animatable.snapTo(snapFrom)
            }
            if (animatable.value != targetValue || animatable.targetValue != targetValue) {
                animatable.animateTo(
                    targetValue = targetValue,
                    animationSpec = springSpec
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            val remaining = activeCounter.decrementAndGet().coerceAtLeast(0)
            _activeSpringCount.value = remaining
        }
    }

    /**
     * Executes a budgeted [Animatable] color transition using the unified spring physics.
     */
    suspend fun animateColor(
        animatable: Animatable<Color, AnimationVector4D>,
        targetColor: Color,
        priority: AnimationPriority = AnimationPriority.SECONDARY,
        springSpec: SpringSpec<Color> = colorSpringSpec
    ) {
        if (!shouldAnimate(priority)) {
            animatable.snapTo(targetColor)
            return
        }
        val currentActive = activeCounter.incrementAndGet()
        _activeSpringCount.value = currentActive
        try {
            if (animatable.value != targetColor || animatable.targetValue != targetColor) {
                animatable.animateTo(
                    targetValue = targetColor,
                    animationSpec = springSpec
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            val remaining = activeCounter.decrementAndGet().coerceAtLeast(0)
            _activeSpringCount.value = remaining
        }
    }

    /**
     * Convenience helper for creating a [ColorAnimatable] backed by this controller's conventions.
     */
    fun createColorAnimatable(initialColor: Color): Animatable<Color, AnimationVector4D> =
        ColorAnimatable(initialColor)

    /**
     * Clears cached channels (useful in tests or when resetting UI state).
     */
    fun clearChannels() {
        floatChannels.clear()
        navigationChannels.clear()
    }

    companion object {
        const val DEFAULT_MAX_CONCURRENT_SPRINGS = 6

        // Canonical screen-level & navigation channel keys
        const val CHANNEL_MAIN_TAB_NAV = "nav_main_tab"
        const val CHANNEL_THEME_ICON_NAV = "nav_theme_icon"
        const val CHANNEL_DASHBOARD_SUBTAB_NAV = "nav_dashboard_subtab"
        const val CHANNEL_TREE_DRILL_NAV = "nav_tree_portfolio_drill"
        const val CHANNEL_REPORTS_SECTION_NAV = "nav_reports_section"
        const val CHANNEL_WIZARD_STEP_NAV = "nav_wizard_step"
        const val CHANNEL_SCANNER_STEP_NAV = "nav_scanner_step"
        const val CHANNEL_TOUR_STEP_NAV = "nav_tour_step"
        const val CHANNEL_WIDGET_MODE_NAV = "nav_widget_mode"
        const val CHANNEL_WIDGET_SHEET_ENTRANCE = "nav_widget_sheet_entrance"
        const val CHANNEL_OVERLAY_CONNECTIVITY = "overlay_connectivity_privacy"
        const val CHANNEL_OVERLAY_SECURITY_LOCK = "overlay_security_lock"
        const val CHANNEL_OVERLAY_ONBOARDING_TOUR = "overlay_onboarding_tour"
        const val CHANNEL_BANNER_CELEBRATION = "banner_celebration"
        const val CHANNEL_BANNER_TOAST = "banner_toast"
        const val CHANNEL_DIALOG_ENTRANCE = "dialog_entrance"

        private val CORE_PERSISTENT_CHANNELS: Set<String> = setOf(
            CHANNEL_MAIN_TAB_NAV,
            CHANNEL_THEME_ICON_NAV,
            CHANNEL_DASHBOARD_SUBTAB_NAV,
            CHANNEL_TREE_DRILL_NAV,
            CHANNEL_REPORTS_SECTION_NAV,
            CHANNEL_WIZARD_STEP_NAV
        )

        val PrimaryFloatSpring: SpringSpec<Float> = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
            visibilityThreshold = 0.005f
        )

        val PrimaryIntOffsetSpring: SpringSpec<IntOffset> = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
            visibilityThreshold = IntOffset.VisibilityThreshold
        )

        val PrimaryIntSizeSpring: SpringSpec<IntSize> = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
            visibilityThreshold = IntSize.VisibilityThreshold
        )

        val PrimaryColorSpring: SpringSpec<Color> = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        )

        val PrimaryDpSpring: SpringSpec<Dp> = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
            visibilityThreshold = 0.25.dp
        )
    }
}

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
