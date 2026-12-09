package com.example.core

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager as FrameworkBiometricManager
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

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
        detailDescriptionFa = "سنسور اثر انگشت / تشخیص چهره دستگاه فعال و آماده احراز هویت امن است."
    ),
    NOT_ENROLLED(
        isSupported = true,
        isReadyToAuthenticate = false,
        statusBadgeFa = "بیومتریک ثبت نشده",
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
 * Rich capability snapshot returned by [BiometricPromptAuthenticator.queryCapabilityInfo].
 */
data class BiometricCapabilityInfo(
    val status: BiometricHardwareStatus,
    val hasFingerprint: Boolean,
    val hasFace: Boolean,
    val hasStrongBiometric: Boolean,
    val hasWeakBiometric: Boolean,
    val hasDeviceCredential: Boolean,
    val canOfferBiometricEnroll: Boolean,
    val supportedModalitiesLabelFa: String
)

/**
 * Result of a biometric authentication attempt via AndroidX [BiometricPrompt].
 * Never provides an unauthenticated bypass path.
 */
sealed class BiometricAuthResult {
    data class Success(
        val methodDescriptionFa: String,
        val hardwareBackedCryptoVerified: Boolean = false
    ) : BiometricAuthResult()

    data class Unavailable(val reasonFa: String) : BiometricAuthResult()
    data class CancelledOrFailed(val errorMessageFa: String) : BiometricAuthResult()
}

/**
 * Handle for cancelling an in-flight AndroidX [BiometricPrompt] session cleanly on lifecycle disposal.
 */
fun interface BiometricPromptSession {
    fun cancel()
}

/**
 * Coordinates AndroidX [BiometricPrompt] API integration (Fingerprint, Face Recognition, and
 * optional OS Device Credential fallback) with hardware-backed Android Keystore [BiometricPrompt.CryptoObject]
 * verification when Class 3 (`BIOMETRIC_STRONG`) hardware is available.
 */
object BiometricPromptAuthenticator {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val VAULT_BIOMETRIC_KEY_ALIAS = "tarazino_biometric_vault_aes_key_v1"

    /**
     * Pure, unit-testable mapper from Android framework [FrameworkBiometricManager] result codes and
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
                FrameworkBiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
                FrameworkBiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
                FrameworkBiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricHardwareStatus.HARDWARE_UNAVAILABLE
                FrameworkBiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricHardwareStatus.NO_HARDWARE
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
     * Pure, unit-testable mapper from AndroidX [BiometricManager.canAuthenticate] result codes.
     */
    fun mapAndroidXBiometricStatus(
        canAuthenticateResult: Int,
        hasFingerprintFeature: Boolean,
        hasFaceFeature: Boolean
    ): BiometricHardwareStatus {
        return when (canAuthenticateResult) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricHardwareStatus.HARDWARE_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricHardwareStatus.NO_HARDWARE
            else -> if (hasFingerprintFeature || hasFaceFeature) {
                BiometricHardwareStatus.NOT_ENROLLED
            } else {
                BiometricHardwareStatus.NO_HARDWARE
            }
        }
    }

    /**
     * Resolves the AndroidX `allowedAuthenticators` bitmask while enforcing AndroidX
     * `BiometricPrompt.PromptInfo` API constraints across Android versions.
     */
    fun resolveAllowedAuthenticators(
        sdkInt: Int,
        allowDeviceCredentialFallback: Boolean,
        useStrongCryptoObject: Boolean
    ): Int {
        if (useStrongCryptoObject) {
            return BiometricManager.Authenticators.BIOMETRIC_STRONG
        }
        val canUseDeviceCredential = allowDeviceCredentialFallback && sdkInt >= Build.VERSION_CODES.R
        return if (canUseDeviceCredential) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
    }

    /**
     * Formats a concise Persian label describing detected biometric modalities on this device.
     */
    fun formatSupportedModalitiesLabelFa(
        hasFingerprint: Boolean,
        hasFace: Boolean,
        hasDeviceCredential: Boolean
    ): String {
        return when {
            hasFingerprint && hasFace -> "اثر انگشت و تشخیص چهره"
            hasFingerprint -> "حسگر اثر انگشت"
            hasFace -> "تشخیص چهره (Face Unlock)"
            hasDeviceCredential -> "قفل صفحه اندروید"
            else -> "رمز پین اختصاصی"
        }
    }

    /**
     * Queries the current device's biometric hardware and enrollment state via AndroidX [BiometricManager].
     */
    fun queryHardwareStatus(context: Context): BiometricHardwareStatus {
        return queryCapabilityInfo(context).status
    }

    /**
     * Queries detailed biometric hardware, Class 3/Class 2 readiness, modality flags, and enrollment capability.
     */
    fun queryCapabilityInfo(context: Context): BiometricCapabilityInfo {
        val pm = context.packageManager
        val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val hasFace = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm.hasSystemFeature(PackageManager.FEATURE_FACE)
        } else {
            false
        }

        val bm = BiometricManager.from(context)
        val strongResult = runCatching {
            bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        }.getOrDefault(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE)

        val anyBiometricResult = runCatching {
            bm.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
        }.getOrDefault(strongResult)

        val keyguardSecure = runCatching {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isDeviceSecure == true
        }.getOrDefault(false)

        val deviceCredentialReady = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                bm.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL) ==
                    BiometricManager.BIOMETRIC_SUCCESS
            }.getOrDefault(keyguardSecure)
        } else {
            keyguardSecure
        }

        val status = mapAndroidXBiometricStatus(
            canAuthenticateResult = anyBiometricResult,
            hasFingerprintFeature = hasFingerprint,
            hasFaceFeature = hasFace
        )

        return BiometricCapabilityInfo(
            status = status,
            hasFingerprint = hasFingerprint,
            hasFace = hasFace,
            hasStrongBiometric = strongResult == BiometricManager.BIOMETRIC_SUCCESS,
            hasWeakBiometric = anyBiometricResult == BiometricManager.BIOMETRIC_SUCCESS,
            hasDeviceCredential = deviceCredentialReady,
            canOfferBiometricEnroll = status == BiometricHardwareStatus.NOT_ENROLLED,
            supportedModalitiesLabelFa = formatSupportedModalitiesLabelFa(
                hasFingerprint = hasFingerprint,
                hasFace = hasFace,
                hasDeviceCredential = deviceCredentialReady
            )
        )
    }

    /**
     * Creates an [Intent] that takes the user directly to Android's biometric enrollment settings
     * when hardware is present but no fingerprint or face has been registered yet.
     */
    fun createBiometricEnrollmentIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    FrameworkBiometricManager.Authenticators.BIOMETRIC_STRONG or
                        FrameworkBiometricManager.Authenticators.BIOMETRIC_WEAK
                )
            }
            if (enrollIntent.resolveActivity(context.packageManager) != null) {
                return enrollIntent
            }
        }
        return Intent(Settings.ACTION_SECURITY_SETTINGS)
    }

    /**
     * Launches the AndroidX [BiometricPrompt] dialog for fingerprint or face recognition
     * across API 24–36. Uses a hardware-backed Android Keystore [BiometricPrompt.CryptoObject]
     * when Class 3 (`BIOMETRIC_STRONG`) biometric hardware is ready and device-credential fallback
     * is not requested. Never provides an unauthenticated bypass path.
     */
    fun authenticateWithBiometricPrompt(
        context: Context,
        titleFa: String = "احراز هویت بیومتریک ترازینو",
        subtitleFa: String = "بازگشایی قفل خزانه اطلاعات مالی",
        descriptionFa: String = "برای دسترسی امن به اطلاعات وام‌ها، اقساط و دارایی‌ها، حسگر اثر انگشت یا تشخیص چهره را تایید کنید.",
        negativeButtonTextFa: String = "ورود با رمز پین",
        allowDeviceCredentialFallback: Boolean = false,
        requireExplicitConfirmation: Boolean = false,
        onResult: (BiometricAuthResult) -> Unit
    ): BiometricPromptSession? {
        val capability = queryCapabilityInfo(context)
        val useDeviceCredential = allowDeviceCredentialFallback &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            capability.hasDeviceCredential

        if (!capability.status.isReadyToAuthenticate && !useDeviceCredential) {
            onResult(
                BiometricAuthResult.Unavailable(
                    reasonFa = capability.status.detailDescriptionFa
                )
            )
            return null
        }

        val fragmentActivity = findFragmentActivity(context)
        if (fragmentActivity == null) {
            onResult(
                BiometricAuthResult.Unavailable(
                    reasonFa = "امکان نمایش پنجره بیومتریک در این صفحه وجود ندارد؛ لطفاً از رمز پین استفاده کنید."
                )
            )
            return null
        }

        return try {
            val executor = ContextCompat.getMainExecutor(fragmentActivity)
            val cryptoObject = if (capability.hasStrongBiometric && !useDeviceCredential) {
                createKeystoreCryptoObjectOrNull()
            } else {
                null
            }

            val allowedAuthenticators = resolveAllowedAuthenticators(
                sdkInt = Build.VERSION.SDK_INT,
                allowDeviceCredentialFallback = useDeviceCredential,
                useStrongCryptoObject = cryptoObject != null
            )

            val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(titleFa)
                .setSubtitle(subtitleFa)
                .setDescription(descriptionFa)
                .setConfirmationRequired(requireExplicitConfirmation)
                .setAllowedAuthenticators(allowedAuthenticators)

            val includesDeviceCredential =
                (allowedAuthenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0
            if (!includesDeviceCredential) {
                promptInfoBuilder.setNegativeButtonText(negativeButtonTextFa)
            }

            val promptInfo = promptInfoBuilder.build()

            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    val cryptoVerified = result.cryptoObject?.cipher != null
                    val methodDesc = if (cryptoVerified) {
                        "احراز هویت بیومتریک (${capability.supportedModalitiesLabelFa}) با تایید کلید سخت‌افزاری انجام شد."
                    } else {
                        "احراز هویت بیومتریک (${capability.supportedModalitiesLabelFa}) با موفقیت تایید شد."
                    }
                    onResult(
                        BiometricAuthResult.Success(
                            methodDescriptionFa = methodDesc,
                            hardwareBackedCryptoVerified = cryptoVerified
                        )
                    )
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onResult(
                        BiometricAuthResult.CancelledOrFailed(
                            "اثر انگشت یا چهره شناسایی نشد؛ لطفاً دوباره تلاش کنید."
                        )
                    )
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    when (errorCode) {
                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_HW_NOT_PRESENT,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE,
                        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> {
                            onResult(
                                BiometricAuthResult.Unavailable(
                                    reasonFa = errString.toString().ifBlank { capability.status.detailDescriptionFa }
                                )
                            )
                        }
                        BiometricPrompt.ERROR_LOCKOUT -> {
                            onResult(
                                BiometricAuthResult.CancelledOrFailed(
                                    "تعداد تلاش‌های ناموفق بیومتریک زیاد بود؛ ۳۰ ثانیه صبر کنید یا با رمز پین وارد شوید."
                                )
                            )
                        }
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                            onResult(
                                BiometricAuthResult.Unavailable(
                                    reasonFa = "حسگر بیومتریک به دلیل تلاش ناموفق مکرر موقتاً قفل شده است؛ با رمز پین وارد شوید."
                                )
                            )
                        }
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED -> {
                            onResult(
                                BiometricAuthResult.CancelledOrFailed(
                                    "احراز هویت بیومتریک لغو شد؛ می‌توانید رمز پین خود را وارد کنید."
                                )
                            )
                        }
                        else -> {
                            onResult(
                                BiometricAuthResult.CancelledOrFailed(
                                    errString.toString().ifBlank { "احراز هویت بیومتریک تکمیل نشد." }
                                )
                            )
                        }
                    }
                }
            }

            val biometricPrompt = BiometricPrompt(fragmentActivity, executor, callback)
            if (cryptoObject != null) {
                biometricPrompt.authenticate(promptInfo, cryptoObject)
            } else {
                biometricPrompt.authenticate(promptInfo)
            }

            BiometricPromptSession {
                runCatching { biometricPrompt.cancelAuthentication() }
            }
        } catch (_: Throwable) {
            onResult(
                BiometricAuthResult.Unavailable(
                    reasonFa = capability.status.detailDescriptionFa
                )
            )
            null
        }
    }

    /**
     * Generates or loads an AES-256-GCM key in Android Keystore that requires user biometric
     * authentication per use, returning a [BiometricPrompt.CryptoObject] for Class 3 verification.
     * Returns null safely on emulators or devices where hardware-backed Keystore cipher init fails,
     * allowing fallback to standard AndroidX [BiometricPrompt] authentication.
     */
    private fun createKeystoreCryptoObjectOrNull(): BiometricPrompt.CryptoObject? {
        return try {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val secretKey = getOrCreateBiometricSecretKey(keyStore)
            val cipher = Cipher.getInstance(
                "${KeyProperties.KEY_ALGORITHM_AES}/${KeyProperties.BLOCK_MODE_GCM}/${KeyProperties.ENCRYPTION_PADDING_NONE}"
            )
            try {
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                BiometricPrompt.CryptoObject(cipher)
            } catch (_: KeyPermanentlyInvalidatedException) {
                // User enrolled or changed biometrics on the device; regenerate fresh key
                runCatching { keyStore.deleteEntry(VAULT_BIOMETRIC_KEY_ALIAS) }
                val refreshedKey = getOrCreateBiometricSecretKey(keyStore)
                cipher.init(Cipher.ENCRYPT_MODE, refreshedKey)
                BiometricPrompt.CryptoObject(cipher)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun getOrCreateBiometricSecretKey(keyStore: KeyStore): SecretKey {
        val existing = keyStore.getKey(VAULT_BIOMETRIC_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val builder = KeyGenParameterSpec.Builder(
            VAULT_BIOMETRIC_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setInvalidatedByBiometricEnrollment(true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        }
        keyGenerator.init(builder.build())
        return keyGenerator.generateKey()
    }

    fun findFragmentActivity(context: Context): FragmentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is FragmentActivity) return current
            current = current.baseContext
        }
        return null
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
