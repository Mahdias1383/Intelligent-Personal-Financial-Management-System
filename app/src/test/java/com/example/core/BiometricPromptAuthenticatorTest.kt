package com.example.core

import android.hardware.biometrics.BiometricManager
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricPromptAuthenticatorTest {

    @Test
    fun `mapBiometricStatus returns READY when BiometricManager reports BIOMETRIC_SUCCESS`() {
        val status = BiometricPromptAuthenticator.mapBiometricStatus(
            sdkInt = Build.VERSION_CODES.R,
            biometricManagerResult = BiometricManager.BIOMETRIC_SUCCESS,
            hasFingerprintFeature = true,
            hasFaceFeature = false
        )

        assertEquals(BiometricHardwareStatus.READY, status)
        assertTrue(status.isSupported)
        assertTrue(status.isReadyToAuthenticate)
    }

    @Test
    fun `mapBiometricStatus returns NOT_ENROLLED when hardware is present but no biometrics enrolled`() {
        val status = BiometricPromptAuthenticator.mapBiometricStatus(
            sdkInt = Build.VERSION_CODES.R,
            biometricManagerResult = BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            hasFingerprintFeature = true,
            hasFaceFeature = true
        )

        assertEquals(BiometricHardwareStatus.NOT_ENROLLED, status)
        assertTrue(status.isSupported)
        assertFalse(status.isReadyToAuthenticate)
    }

    @Test
    fun `mapBiometricStatus returns NO_HARDWARE when neither fingerprint nor face hardware exists`() {
        val status = BiometricPromptAuthenticator.mapBiometricStatus(
            sdkInt = Build.VERSION_CODES.R,
            biometricManagerResult = BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            hasFingerprintFeature = false,
            hasFaceFeature = false
        )

        assertEquals(BiometricHardwareStatus.NO_HARDWARE, status)
        assertFalse(status.isSupported)
        assertFalse(status.isReadyToAuthenticate)
    }

    @Test
    fun `mapBiometricStatus falls back to feature flags on pre-Q API levels`() {
        val readyStatus = BiometricPromptAuthenticator.mapBiometricStatus(
            sdkInt = Build.VERSION_CODES.P,
            biometricManagerResult = null,
            hasFingerprintFeature = true,
            hasFaceFeature = false
        )
        assertEquals(BiometricHardwareStatus.READY, readyStatus)

        val noHwStatus = BiometricPromptAuthenticator.mapBiometricStatus(
            sdkInt = Build.VERSION_CODES.P,
            biometricManagerResult = null,
            hasFingerprintFeature = false,
            hasFaceFeature = false
        )
        assertEquals(BiometricHardwareStatus.NO_HARDWARE, noHwStatus)
    }

    @Test
    fun `mapAndroidXBiometricStatus accurately maps all AndroidX BiometricManager codes`() {
        assertEquals(
            BiometricHardwareStatus.READY,
            BiometricPromptAuthenticator.mapAndroidXBiometricStatus(
                canAuthenticateResult = androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS,
                hasFingerprintFeature = true,
                hasFaceFeature = true
            )
        )
        assertEquals(
            BiometricHardwareStatus.NOT_ENROLLED,
            BiometricPromptAuthenticator.mapAndroidXBiometricStatus(
                canAuthenticateResult = androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
                hasFingerprintFeature = true,
                hasFaceFeature = false
            )
        )
        assertEquals(
            BiometricHardwareStatus.HARDWARE_UNAVAILABLE,
            BiometricPromptAuthenticator.mapAndroidXBiometricStatus(
                canAuthenticateResult = androidx.biometric.BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
                hasFingerprintFeature = true,
                hasFaceFeature = false
            )
        )
        assertEquals(
            BiometricHardwareStatus.NO_HARDWARE,
            BiometricPromptAuthenticator.mapAndroidXBiometricStatus(
                canAuthenticateResult = androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
                hasFingerprintFeature = false,
                hasFaceFeature = false
            )
        )
    }

    @Test
    fun `resolveAllowedAuthenticators enforces strong crypto and device credential API rules`() {
        val cryptoFlags = BiometricPromptAuthenticator.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            allowDeviceCredentialFallback = true,
            useStrongCryptoObject = true
        )
        assertEquals(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG, cryptoFlags)

        val biometricOnlyFlags = BiometricPromptAuthenticator.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            allowDeviceCredentialFallback = false,
            useStrongCryptoObject = false
        )
        assertEquals(
            androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK,
            biometricOnlyFlags
        )

        val deviceCredentialFallbackFlags = BiometricPromptAuthenticator.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.R,
            allowDeviceCredentialFallback = true,
            useStrongCryptoObject = false
        )
        assertTrue(
            (deviceCredentialFallbackFlags and androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0
        )

        // Pre-R (API 29) must not combine BIOMETRIC_WEAK with DEVICE_CREDENTIAL
        val preRFlags = BiometricPromptAuthenticator.resolveAllowedAuthenticators(
            sdkInt = Build.VERSION_CODES.Q,
            allowDeviceCredentialFallback = true,
            useStrongCryptoObject = false
        )
        assertFalse(
            (preRFlags and androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0
        )
    }

    @Test
    fun `formatSupportedModalitiesLabelFa formats fingerprint, face, and fallback labels`() {
        assertEquals(
            "اثر انگشت و تشخیص چهره",
            BiometricPromptAuthenticator.formatSupportedModalitiesLabelFa(
                hasFingerprint = true,
                hasFace = true,
                hasDeviceCredential = true
            )
        )
        assertEquals(
            "حسگر اثر انگشت",
            BiometricPromptAuthenticator.formatSupportedModalitiesLabelFa(
                hasFingerprint = true,
                hasFace = false,
                hasDeviceCredential = false
            )
        )
        assertEquals(
            "تشخیص چهره (Face Unlock)",
            BiometricPromptAuthenticator.formatSupportedModalitiesLabelFa(
                hasFingerprint = false,
                hasFace = true,
                hasDeviceCredential = false
            )
        )
        assertEquals(
            "قفل صفحه اندروید",
            BiometricPromptAuthenticator.formatSupportedModalitiesLabelFa(
                hasFingerprint = false,
                hasFace = false,
                hasDeviceCredential = true
            )
        )
    }
}
