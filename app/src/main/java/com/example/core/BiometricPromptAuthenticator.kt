package com.example.core

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Hardware capability and enrollment status for biometric authentication
 * (Fingerprint, Face Unlock, or Iris).
 */
enum class BiometricHardwareStatus(
    val isSupported: Boolean,
    val isReadyToAuthenticate: Boolean,
    val statusBadgeFa: String,
    val detailDescriptionFa: String
) {
    READY(
        isSupported = true,
        isReadyToAuthenticate = true,
        statusBadgeFa = "حسگر بیومتریک آماده",
        detailDescriptionFa = "سنسور اثر انگشت / تشخیص چهره دستگاه فعال و آماده احراز هویت است."
    ),
    NOT_ENROLLED(
        isSupported = true,
        isReadyToAuthenticate = false,
        statusBadgeFa = "اثر انگشت ثبت نشده",
        detailDescriptionFa = "سخت‌افزار بیومتریک موجود است؛ از تنظیمات اندروید اثر انگشت یا چهره ثبت کنید یا از رمز پین استفاده نمایید."
    ),
    HARDWARE_UNAVAILABLE(
        isSupported = false,
        isReadyToAuthenticate = false,
        statusBadgeFa = "سنسور موقتاً در دسترس نیست",
        detailDescriptionFa = "حسگر بیومتریک دستگاه در حال حاضر مشغول یا غیرفعال است؛ لطفاً از رمز پین استفاده کنید."
    ),
    NO_HARDWARE(
        isSupported = false,
        isReadyToAuthenticate = false,
        statusBadgeFa = "فاقد حسگر سخت‌افزاری",
        detailDescriptionFa = "این دستگاه فاقد حسگر سخت‌افزاری اثر انگشت یا تشخیص چهره است؛ لطفاً از رمز پین استفاده کنید."
    )
}

/**
 * Result of a biometric authentication attempt via Android's native [BiometricPrompt].
 * Never provides an unauthenticated bypass path.
 */
sealed class BiometricAuthResult {
    data class Success(val methodDescriptionFa: String) : BiometricAuthResult()
    data class Unavailable(val reasonFa: String) : BiometricAuthResult()
    data class CancelledOrFailed(val errorMessageFa: String) : BiometricAuthResult()
}

/**
 * Coordinates real Android [BiometricPrompt] authentication (Fingerprint & Face Unlock,
 * and optional OS Device Credential fallback on API 30+ when biometric-only mode is active)
 * to protect sensitive offline financial data in Tarazino.
 */
object BiometricPromptAuthenticator {

    /**
     * Pure, unit-testable mapper from Android [BiometricManager] result codes and
     * package manager feature flags to [BiometricHardwareStatus].
     */
    fun mapBiometricStatus(
        sdkInt: Int,
        biometricManagerResult: Int?,
        hasFingerprintFeature: Boolean,
        hasFaceFeature: Boolean
    ): BiometricHardwareStatus {
        if (sdkInt >= Build.VERSION_CODES.Q && biometricManagerResult != null) {
            return when (biometricManagerResult) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricHardwareStatus.HARDWARE_UNAVAILABLE
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricHardwareStatus.NO_HARDWARE
                else -> if (hasFingerprintFeature || hasFaceFeature) {
                    BiometricHardwareStatus.NOT_ENROLLED
                } else {
                    BiometricHardwareStatus.NO_HARDWARE
                }
            }
        }
        return if (hasFingerprintFeature || hasFaceFeature) {
            BiometricHardwareStatus.READY
        } else {
            BiometricHardwareStatus.NO_HARDWARE
        }
    }

    /**
     * Queries the current device's biometric hardware and enrollment state.
     */
    fun queryHardwareStatus(context: Context): BiometricHardwareStatus {
        val pm = context.packageManager
        val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val hasFace = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm.hasSystemFeature(PackageManager.FEATURE_FACE)
        } else {
            false
        }

        val managerResult = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bm = context.getSystemService(BiometricManager::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    bm?.canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK
                    )
                } else {
                    @Suppress("DEPRECATION")
                    bm?.canAuthenticate()
                }
            }.getOrNull()
        } else {
            null
        }

        return mapBiometricStatus(
            sdkInt = Build.VERSION.SDK_INT,
            biometricManagerResult = managerResult,
            hasFingerprintFeature = hasFingerprint,
            hasFaceFeature = hasFace
        )
    }

    /**
     * Launches the native Android [BiometricPrompt] dialog for fingerprint or face unlock
     * on API 28+ devices when hardware is ready. Never bypasses authentication if hardware
     * is unavailable or un-enrolled.
     *
     * @param allowDeviceCredentialFallback When true on API 30+, permits real Android OS
     * device lock-screen credential (device PIN/pattern/password) alongside biometrics.
     */
    fun authenticateWithBiometricPrompt(
        context: Context,
        titleFa: String = "احراز هویت بیومتریک ترازینو",
        subtitleFa: String = "بازگشایی قفل خزانه اطلاعات مالی",
        descriptionFa: String = "برای دسترسی به اطلاعات وام‌ها، اقساط و حساب‌ها، حسگر اثر انگشت یا تشخیص چهره را تایید کنید.",
        negativeButtonTextFa: String = "ورود با رمز پین",
        allowDeviceCredentialFallback: Boolean = false,
        onResult: (BiometricAuthResult) -> Unit
    ): CancellationSignal? {
        val hwStatus = queryHardwareStatus(context)
        val useDeviceCredential = allowDeviceCredentialFallback && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onResult(
                BiometricAuthResult.Unavailable(
                    reasonFa = "نسخه اندروید این دستگاه از احراز هویت بیومتریک پشتیبانی نمی‌کند؛ لطفاً از رمز پین استفاده کنید."
                )
            )
            return null
        }

        if (!hwStatus.isReadyToAuthenticate && !useDeviceCredential) {
            onResult(
                BiometricAuthResult.Unavailable(
                    reasonFa = hwStatus.detailDescriptionFa
                )
            )
            return null
        }

        return try {
            val executor = ContextCompat.getMainExecutor(context)
            val builder = BiometricPrompt.Builder(context)
                .setTitle(titleFa)
                .setSubtitle(subtitleFa)
                .setDescription(descriptionFa)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val authenticators = if (useDeviceCredential) {
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                } else {
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                }
                builder.setAllowedAuthenticators(authenticators)
            }

            if (!useDeviceCredential) {
                builder.setNegativeButton(
                    negativeButtonTextFa,
                    executor
                ) { _, _ ->
                    onResult(
                        BiometricAuthResult.CancelledOrFailed(
                            "احراز هویت بیومتریک لغو شد؛ می‌توانید رمز پین خود را وارد کنید."
                        )
                    )
                }
            }

            val prompt = builder.build()
            val cancellationSignal = CancellationSignal()

            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        super.onAuthenticationSucceeded(result)
                        onResult(
                            BiometricAuthResult.Success(
                                methodDescriptionFa = "احراز هویت بیومتریک (اثر انگشت / تشخیص چهره) با موفقیت تایید شد."
                            )
                        )
                    }

                    override fun onAuthenticationHelp(helpCode: Int, helpString: CharSequence?) {
                        super.onAuthenticationHelp(helpCode, helpString)
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        onResult(
                            BiometricAuthResult.CancelledOrFailed(
                                "اثر انگشت یا چهره شناسایی نشد؛ دوباره تلاش کنید."
                            )
                        )
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        super.onAuthenticationError(errorCode, errString)
                        if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE ||
                            errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL
                        ) {
                            onResult(
                                BiometricAuthResult.Unavailable(
                                    reasonFa = errString?.toString() ?: hwStatus.detailDescriptionFa
                                )
                            )
                        } else {
                            onResult(
                                BiometricAuthResult.CancelledOrFailed(
                                    errString?.toString() ?: "احراز هویت بیومتریک تکمیل نشد."
                                )
                            )
                        }
                    }
                }
            )
            cancellationSignal
        } catch (_: Throwable) {
            onResult(
                BiometricAuthResult.Unavailable(
                    reasonFa = hwStatus.detailDescriptionFa
                )
            )
            null
        }
    }

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
