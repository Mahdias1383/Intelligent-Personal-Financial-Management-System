package com.example.ui.theme

import com.example.data.TarazinoThemeMode
import kotlin.math.pow

/**
 * Pure domain helper powering the **Deep Teal Light <-> High-Contrast Late-Night Dark**
 * theme switcher and providing WCAG 2.1 luminance contrast verification.
 */
object ThemeSwitcherEngine {

    /**
     * Canonical "Deep Teal" Light Mode (`مروارید صبح` — #0F6B66 Deep Persian Teal on crisp Alabaster).
     */
    val DEEP_TEAL_LIGHT_MODE: TarazinoThemeMode = TarazinoThemeMode.ALABASTER_LIGHT

    /**
     * Dedicated High-Contrast Dark Mode engineered for late-night financial management
     * (true OLED dark canvas, razor-sharp borders, WCAG AAA luminous teal & warm gold typography).
     */
    val HIGH_CONTRAST_DARK_MODE: TarazinoThemeMode = TarazinoThemeMode.HIGH_CONTRAST_NIGHT_DARK

    fun isDarkThemeMode(mode: TarazinoThemeMode): Boolean = when (mode) {
        TarazinoThemeMode.ALABASTER_LIGHT,
        TarazinoThemeMode.PERSIAN_TURQUOISE_LIGHT -> false
        TarazinoThemeMode.OBSIDIAN_EMERALD_DARK,
        TarazinoThemeMode.HIGH_CONTRAST_NIGHT_DARK,
        TarazinoThemeMode.DEEP_SAPPHIRE,
        TarazinoThemeMode.MIDNIGHT_GOLD,
        TarazinoThemeMode.VELVET_AMETHYST -> true
    }

    fun isHighContrastNightMode(mode: TarazinoThemeMode): Boolean =
        mode == HIGH_CONTRAST_DARK_MODE

    /**
     * One-tap switcher between **Deep Teal Light Mode** and **High-Contrast Late-Night Dark Mode**:
     * - From any Light mode -> switches directly to [HIGH_CONTRAST_DARK_MODE].
     * - From any Dark mode -> switches directly to [DEEP_TEAL_LIGHT_MODE].
     */
    fun toggleDeepTealLightAndHighContrastDark(current: TarazinoThemeMode): TarazinoThemeMode {
        return if (isDarkThemeMode(current)) {
            DEEP_TEAL_LIGHT_MODE
        } else {
            HIGH_CONTRAST_DARK_MODE
        }
    }

    fun nextToggleActionLabelFa(current: TarazinoThemeMode): String {
        return if (isDarkThemeMode(current)) {
            "تغییر به حالت روشن (فیروزه تیره)"
        } else {
            "تغییر به حالت تاریک پُرکنتراست شبانه"
        }
    }

    /**
     * Resolves the effective Material 3 [TarazinoThemeMode] taking into account
     * manual selection vs. dynamic Android system Dark Mode (`followSystemDarkMode`).
     */
    fun resolveEffectiveThemeMode(
        themeMode: TarazinoThemeMode,
        followSystemDarkMode: Boolean,
        systemInDarkTheme: Boolean,
        preferredDarkThemeMode: TarazinoThemeMode = TarazinoThemeMode.OBSIDIAN_EMERALD_DARK,
        preferredLightThemeMode: TarazinoThemeMode = DEEP_TEAL_LIGHT_MODE
    ): TarazinoThemeMode {
        if (!followSystemDarkMode) return themeMode
        return if (systemInDarkTheme) {
            if (isDarkThemeMode(preferredDarkThemeMode)) preferredDarkThemeMode
            else TarazinoThemeMode.OBSIDIAN_EMERALD_DARK
        } else {
            if (!isDarkThemeMode(preferredLightThemeMode)) preferredLightThemeMode
            else DEEP_TEAL_LIGHT_MODE
        }
    }

    /**
     * Toggles global dark mode ON or OFF while preserving the user's preferred Dark and Light
     * Material 3 palettes.
     */
    fun toggleGlobalDarkMode(
        isCurrentlyDark: Boolean,
        preferredDarkThemeMode: TarazinoThemeMode = TarazinoThemeMode.OBSIDIAN_EMERALD_DARK,
        preferredLightThemeMode: TarazinoThemeMode = DEEP_TEAL_LIGHT_MODE
    ): TarazinoThemeMode {
        return if (isCurrentlyDark) {
            if (!isDarkThemeMode(preferredLightThemeMode)) preferredLightThemeMode
            else DEEP_TEAL_LIGHT_MODE
        } else {
            if (isDarkThemeMode(preferredDarkThemeMode)) preferredDarkThemeMode
            else TarazinoThemeMode.OBSIDIAN_EMERALD_DARK
        }
    }

    fun activeModeSummaryFa(
        effectiveMode: TarazinoThemeMode,
        followSystemDarkMode: Boolean
    ): String {
        val polarity = if (isDarkThemeMode(effectiveMode)) "حالت تاریک" else "حالت روشن"
        return if (followSystemDarkMode) {
            "$polarity (خودکار سیستم) • ${effectiveMode.labelFa}"
        } else {
            "$polarity • ${effectiveMode.labelFa}"
        }
    }

    /**
     * Computes exact WCAG 2.1 contrast ratio (`1.0..21.0`) between two ARGB hex colors.
     */
    fun contrastRatio(foregroundArgb: Long, backgroundArgb: Long): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0

        fun linearize(channel: Double): Double =
            if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }
}
