package com.example.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PinLockoutState(
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
)

object SecurityVaultEngine {

    const val SECURITY_SALT = "TARAZINO_VAULT_SALT_2026"
    const val PBKDF2_PREFIX = "pbkdf2_v2"
    const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256

    const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
    private const val LOCKOUT_TIER1_MS = 30_000L   // 30 seconds (attempts 5..6)
    private const val LOCKOUT_TIER2_MS = 120_000L  // 2 minutes (attempts 7..8)
    private const val LOCKOUT_TIER3_MS = 300_000L  // 5 minutes (attempts 9+)

    val AUTO_LOCK_TIMEOUT_PRESETS_MINUTES: List<Int> = listOf(0, 1, 5, 15)

    private val secureRandom = SecureRandom()

    /**
     * Derives a per-secret randomly salted PBKDF2-HMAC-SHA256 hash for PINs and
     * security recovery answers.
     *
     * Format: `pbkdf2_v2:<iterations>:<saltHex>:<hashHex>`
     */
    fun hashWithSalt(rawSecret: String): String {
        val normalized = normalizeSecret(rawSecret)
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = derivePbkdf2(normalized, salt, PBKDF2_ITERATIONS)
        return "$PBKDF2_PREFIX:$PBKDF2_ITERATIONS:${salt.toHexString()}:${derived.toHexString()}"
    }

    /**
     * Legacy v1 single-pass SHA-256 helper retained solely for verifying and
     * transparently migrating hashes stored by earlier versions of the app.
     */
    internal fun computeLegacySha256Hex(rawSecret: String): String {
        val normalized = normalizeSecret(rawSecret)
        val payload = "$SECURITY_SALT:$normalized"
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(payload.toByteArray(Charsets.UTF_8))
        return bytes.toHexString()
    }

    /**
     * Constant-time verification for stored PIN hashes.
     * Rejects blank stored hashes to prevent empty-hash authentication bypass.
     */
    fun verifyPin(inputPin: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || inputPin.isBlank()) return false
        return verifySecret(inputPin, storedHash)
    }

    /**
     * Constant-time verification for security recovery answers.
     */
    fun verifyRecoveryAnswer(inputAnswer: String, storedRecoveryHash: String): Boolean {
        if (storedRecoveryHash.isBlank() || inputAnswer.isBlank()) return false
        return verifySecret(inputAnswer, storedRecoveryHash)
    }

    /**
     * Returns true when a stored hash uses the legacy v1 format and should be
     * transparently re-hashed with PBKDF2-HMAC-SHA256 after successful verification.
     */
    fun needsHashUpgrade(storedHash: String): Boolean {
        return storedHash.isNotBlank() && !storedHash.startsWith("$PBKDF2_PREFIX:")
    }

    fun isValidPinFormat(pin: String): Boolean {
        val clean = PersianCurrencyEngine.toEnglishDigits(pin.trim())
        return (clean.length == 4 || clean.length == 6) && clean.all { it.isDigit() }
    }

    /**
     * Returns remaining brute-force lockout cooldown in whole seconds (ceiling), or 0 if unlocked.
     */
    fun getRemainingLockoutSeconds(state: PinLockoutState, nowEpochMs: Long): Int {
        val remainingMs = state.lockoutUntilEpochMs - nowEpochMs
        if (remainingMs <= 0L) return 0
        return ((remainingMs + 999L) / 1000L).toInt()
    }

    fun isLockedOut(state: PinLockoutState, nowEpochMs: Long): Boolean {
        return getRemainingLockoutSeconds(state, nowEpochMs) > 0
    }

    /**
     * Escalating brute-force protection policy:
     * - Attempts 1..4: immediate retry allowed
     * - Attempts 5..6: 30 seconds cooldown
     * - Attempts 7..8: 2 minutes cooldown
     * - Attempts 9+: 5 minutes cooldown
     */
    fun recordFailedPinAttempt(current: PinLockoutState, nowEpochMs: Long): PinLockoutState {
        val nextAttempts = current.failedAttempts + 1
        val cooldownMs = when {
            nextAttempts < MAX_ATTEMPTS_BEFORE_LOCKOUT -> 0L
            nextAttempts <= 6 -> LOCKOUT_TIER1_MS
            nextAttempts <= 8 -> LOCKOUT_TIER2_MS
            else -> LOCKOUT_TIER3_MS
        }
        val nextUntil = if (cooldownMs > 0L) {
            maxOf(current.lockoutUntilEpochMs, nowEpochMs + cooldownMs)
        } else {
            0L
        }
        return PinLockoutState(
            failedAttempts = nextAttempts,
            lockoutUntilEpochMs = nextUntil
        )
    }

    fun resetLockoutState(): PinLockoutState = PinLockoutState(failedAttempts = 0, lockoutUntilEpochMs = 0L)

    /**
     * Pure evaluator determining whether the app should auto-lock when returning from background.
     *
     * @param autoLockMinutes 0 = immediate, 1 = 1 min, 5 = 5 min, 15 = 15 min
     */
    fun shouldAutoLockAfterBackground(
        hasActiveLock: Boolean,
        backgroundedAtEpochMs: Long?,
        resumedAtEpochMs: Long,
        autoLockMinutes: Int
    ): Boolean {
        if (!hasActiveLock || backgroundedAtEpochMs == null) return false
        if (autoLockMinutes <= 0) return true
        val elapsedMs = (resumedAtEpochMs - backgroundedAtEpochMs).coerceAtLeast(0L)
        return elapsedMs >= autoLockMinutes.toLong() * 60_000L
    }

    fun autoLockLabelFa(minutes: Int): String = when {
        minutes <= 0 -> "فوری"
        minutes == 1 -> "۱ دقیقه"
        minutes == 5 -> "۵ دقیقه"
        minutes == 15 -> "۱۵ دقیقه"
        else -> "${PersianCurrencyEngine.toPersianDigits(minutes.toString())} دقیقه"
    }

    private fun verifySecret(rawSecret: String, storedHash: String): Boolean {
        val normalized = normalizeSecret(rawSecret)
        if (storedHash.startsWith("$PBKDF2_PREFIX:")) {
            val parts = storedHash.split(':')
            if (parts.size != 4) return false
            val iterations = parts[1].toIntOrNull() ?: return false
            if (iterations < 10_000 || iterations > 1_000_000) return false
            val salt = hexToBytesOrNull(parts[2]) ?: return false
            val expectedBytes = hexToBytesOrNull(parts[3]) ?: return false
            val computed = derivePbkdf2(normalized, salt, iterations)
            return MessageDigest.isEqual(computed, expectedBytes)
        }
        // Backward-compatible verification for legacy 64-character hex SHA-256 digests
        if (storedHash.length == 64) {
            val expectedBytes = hexToBytesOrNull(storedHash) ?: return false
            val computed = computeLegacySha256Bytes(normalized)
            return MessageDigest.isEqual(computed, expectedBytes)
        }
        return false
    }

    private fun normalizeSecret(rawSecret: String): String {
        return PersianCurrencyEngine.toEnglishDigits(rawSecret.trim().lowercase())
    }

    private fun derivePbkdf2(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = secret.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun computeLegacySha256Bytes(normalizedSecret: String): ByteArray {
        val payload = "$SECURITY_SALT:$normalizedSecret"
        return MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
    }

    private fun ByteArray.toHexString(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytesOrNull(hex: String): ByteArray? {
        if (hex.length % 2 != 0 || hex.isEmpty()) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi == -1 || lo == -1) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
