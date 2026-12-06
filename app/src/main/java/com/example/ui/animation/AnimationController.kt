package com.example.ui.animation

import androidx.compose.animation.Animatable as ColorAnimatable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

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
 * Read [progress.value] and [slideDirection] strictly inside `graphicsLayer` or draw-phase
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
 * Standardized, central animation controller and spring-physics provider for Tarazino.
 *
 * Responsibilities:
 * 1. **Standardized Spring Physics**: Single source of truth for all UI [SpringSpec] instances
 *    configured with `stiffness = Spring.StiffnessLow` and
 *    `dampingRatio = Spring.DampingRatioMediumBouncy`, exposing both typed cached specs
 *    ([floatSpringSpec], [pressScaleSpringSpec], [themeMorphSpringSpec], [angularSpringSpec],
 *    [colorSpringSpec], [intOffsetSpringSpec], [intSizeSpringSpec], [dpSpringSpec],
 *    [offsetSpringSpec], [rectSpringSpec]) and a generic [springSpec] factory.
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
    initialReducedMotion: Boolean = false,
    val stiffness: Float = DEFAULT_STIFFNESS,
    val dampingRatio: Float = DEFAULT_DAMPING_RATIO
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

    private val usesDefaultPhysics: Boolean =
        stiffness == DEFAULT_STIFFNESS && dampingRatio == DEFAULT_DAMPING_RATIO

    /**
     * Standardized generic [SpringSpec] factory returning physics configured with this controller's
     * [stiffness] (`Spring.StiffnessLow`) and [dampingRatio] (`Spring.DampingRatioMediumBouncy`).
     */
    fun <T> springSpec(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = dampingRatio,
        stiffness = stiffness,
        visibilityThreshold = visibilityThreshold
    )

    // Standardized, cached typed SpringSpec accessors (zero per-frame allocations)
    val floatSpringSpec: SpringSpec<Float> =
        if (usesDefaultPhysics) PrimaryFloatSpring else springSpec(visibilityThreshold = 0.005f)

    val pressScaleSpringSpec: SpringSpec<Float> =
        if (usesDefaultPhysics) PressScaleFloatSpring else springSpec(visibilityThreshold = 0.004f)

    val themeMorphSpringSpec: SpringSpec<Float> =
        if (usesDefaultPhysics) ThemeMorphFloatSpring else springSpec(visibilityThreshold = 0.015f)

    val angularSpringSpec: SpringSpec<Float> =
        if (usesDefaultPhysics) AngularFloatSpring else springSpec(visibilityThreshold = 0.5f)

    val colorSpringSpec: SpringSpec<Color> =
        if (usesDefaultPhysics) PrimaryColorSpring else springSpec()

    val intOffsetSpringSpec: SpringSpec<IntOffset> =
        if (usesDefaultPhysics) PrimaryIntOffsetSpring
        else springSpec(visibilityThreshold = IntOffset.VisibilityThreshold)

    val intSizeSpringSpec: SpringSpec<IntSize> =
        if (usesDefaultPhysics) PrimaryIntSizeSpring
        else springSpec(visibilityThreshold = IntSize.VisibilityThreshold)

    val dpSpringSpec: SpringSpec<Dp> =
        if (usesDefaultPhysics) PrimaryDpSpring else springSpec(visibilityThreshold = 0.25.dp)

    val offsetSpringSpec: SpringSpec<Offset> =
        if (usesDefaultPhysics) PrimaryOffsetSpring
        else springSpec(visibilityThreshold = Offset.VisibilityThreshold)

    val rectSpringSpec: SpringSpec<Rect> =
        if (usesDefaultPhysics) PrimaryRectSpring
        else springSpec(visibilityThreshold = Rect.VisibilityThreshold)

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
     * Executes a budgeted [Animatable] Dp transition using [dpSpringSpec].
     */
    suspend fun animateDp(
        animatable: Animatable<Dp, AnimationVector1D>,
        targetValue: Dp,
        priority: AnimationPriority = AnimationPriority.PRIMARY,
        springSpec: SpringSpec<Dp> = dpSpringSpec
    ) {
        if (!shouldAnimate(priority)) {
            animatable.snapTo(targetValue)
            return
        }
        val currentActive = activeCounter.incrementAndGet()
        _activeSpringCount.value = currentActive
        try {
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
     * Executes a budgeted [Animatable] [IntOffset] transition using [intOffsetSpringSpec].
     */
    suspend fun animateIntOffset(
        animatable: Animatable<IntOffset, AnimationVector2D>,
        targetValue: IntOffset,
        priority: AnimationPriority = AnimationPriority.PRIMARY,
        springSpec: SpringSpec<IntOffset> = intOffsetSpringSpec
    ) {
        if (!shouldAnimate(priority)) {
            animatable.snapTo(targetValue)
            return
        }
        val currentActive = activeCounter.incrementAndGet()
        _activeSpringCount.value = currentActive
        try {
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

    // Standardized Animatable factory helpers aligned with controller visibility thresholds
    fun createFloatAnimatable(
        initialValue: Float,
        visibilityThreshold: Float = floatSpringSpec.visibilityThreshold ?: 0.005f
    ): Animatable<Float, AnimationVector1D> =
        Animatable(initialValue = initialValue, visibilityThreshold = visibilityThreshold)

    fun createColorAnimatable(initialColor: Color): Animatable<Color, AnimationVector4D> =
        ColorAnimatable(initialColor)

    fun createDpAnimatable(
        initialValue: Dp,
        visibilityThreshold: Dp = dpSpringSpec.visibilityThreshold ?: 0.25.dp
    ): Animatable<Dp, AnimationVector1D> =
        Animatable(
            initialValue = initialValue,
            typeConverter = Dp.VectorConverter,
            visibilityThreshold = visibilityThreshold
        )

    fun createIntOffsetAnimatable(
        initialValue: IntOffset,
        visibilityThreshold: IntOffset = intOffsetSpringSpec.visibilityThreshold ?: IntOffset.VisibilityThreshold
    ): Animatable<IntOffset, AnimationVector2D> =
        Animatable(
            initialValue = initialValue,
            typeConverter = IntOffset.VectorConverter,
            visibilityThreshold = visibilityThreshold
        )

    /**
     * Clears cached channels (useful in tests or when resetting UI state).
     */
    fun clearChannels() {
        floatChannels.clear()
        navigationChannels.clear()
    }

    companion object {
        const val DEFAULT_MAX_CONCURRENT_SPRINGS = 6

        /** Standardized application-wide spring stiffness (`Spring.StiffnessLow`). */
        const val DEFAULT_STIFFNESS: Float = Spring.StiffnessLow

        /** Standardized application-wide spring damping ratio (`Spring.DampingRatioMediumBouncy`). */
        const val DEFAULT_DAMPING_RATIO: Float = Spring.DampingRatioMediumBouncy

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
        const val CHANNEL_OVERLAY_LOAN_CALCULATOR = "overlay_loan_calculator"
        const val CHANNEL_OVERLAY_BUDGET_TRACKER = "overlay_budget_tracker"
        const val CHANNEL_OVERLAY_DEBT_STRATEGY = "overlay_debt_strategy"
        const val CHANNEL_OVERLAY_CURRENCY_CONVERTER = "overlay_currency_converter"
        const val CHANNEL_OVERLAY_DEBT_PRIORITY = "overlay_debt_priority"
        const val CHANNEL_OVERLAY_TRANSACTION_TAGS = "overlay_transaction_tags"
        const val CHANNEL_OVERLAY_INFLATION_CALCULATOR = "overlay_inflation_calculator"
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

        /**
         * Standardized static factory for creating a [SpringSpec] configured with
         * `stiffness = Spring.StiffnessLow` and `dampingRatio = Spring.DampingRatioMediumBouncy`.
         */
        fun <T> standardSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
            dampingRatio = DEFAULT_DAMPING_RATIO,
            stiffness = DEFAULT_STIFFNESS,
            visibilityThreshold = visibilityThreshold
        )

        val PrimaryFloatSpring: SpringSpec<Float> = standardSpring(visibilityThreshold = 0.005f)

        val PressScaleFloatSpring: SpringSpec<Float> = standardSpring(visibilityThreshold = 0.004f)

        val ThemeMorphFloatSpring: SpringSpec<Float> = standardSpring(visibilityThreshold = 0.015f)

        val AngularFloatSpring: SpringSpec<Float> = standardSpring(visibilityThreshold = 0.5f)

        val PrimaryIntOffsetSpring: SpringSpec<IntOffset> =
            standardSpring(visibilityThreshold = IntOffset.VisibilityThreshold)

        val PrimaryIntSizeSpring: SpringSpec<IntSize> =
            standardSpring(visibilityThreshold = IntSize.VisibilityThreshold)

        val PrimaryColorSpring: SpringSpec<Color> = standardSpring()

        val PrimaryDpSpring: SpringSpec<Dp> = standardSpring(visibilityThreshold = 0.25.dp)

        val PrimaryOffsetSpring: SpringSpec<Offset> =
            standardSpring(visibilityThreshold = Offset.VisibilityThreshold)

        val PrimaryRectSpring: SpringSpec<Rect> =
            standardSpring(visibilityThreshold = Rect.VisibilityThreshold)
    }
}
