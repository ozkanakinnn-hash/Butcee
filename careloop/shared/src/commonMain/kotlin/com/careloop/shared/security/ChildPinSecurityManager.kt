// PORT-MANUAL: Android sürümünün iOS karşılığı (Keystore yerine Anahtar Zinciri).
package com.careloop.shared.security

import com.careloop.shared.compat.System
import com.careloop.shared.data.secureRandomInt
import com.careloop.shared.platform.Context
import com.careloop.shared.platform.SecureStore
import kotlin.io.encoding.Base64

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data object NotSet : PinVerifyResult
    data class Invalid(val remainingAttempts: Int) : PinVerifyResult
    data class LockedOut(val retryAfterSeconds: Long) : PinVerifyResult
}

/**
 * Cihaza özel, tuzlu PBKDF2 PIN saklama. Tuz, özet, hatalı deneme sayısı ve kilit süresi
 * Anahtar Zinciri'nde (yalnız bu cihaz, kilit açıkken) tutulur. Ham PIN hiçbir yere yazılmaz.
 */
class ChildPinSecurityManager(
    context: Context,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private fun get(k: String) = SecureStore.get(k)
    private fun put(k: String, v: String) = SecureStore.put(k, v)

    fun hasPin(scopeId: String): Boolean = !get(keyHash(scopeId)).isNullOrBlank()

    fun getLockoutRemainingSeconds(scopeId: String): Long {
        val lockedUntil = get(keyLockedUntil(scopeId))?.toLongOrNull() ?: 0L
        val now = clockMs()
        return if (lockedUntil > now) ((lockedUntil - now + 999L) / 1000L) else 0L
    }

    fun setPin(scopeId: String, rawPin: String): Boolean {
        val clean = rawPin.trim()
        if (!isValidPinFormat(clean)) return false
        val salt = ByteArray(16) { secureRandomInt(256).toByte() }
        val derived = pbkdf2(clean, salt)
        val ok = put(keySalt(scopeId), Base64.encode(salt)) && put(keyHash(scopeId), Base64.encode(derived))
        put(keyFailures(scopeId), "0")
        put(keyLockedUntil(scopeId), "0")
        return ok
    }

    fun clearPin(scopeId: String) {
        listOf(keySalt(scopeId), keyHash(scopeId), keyFailures(scopeId), keyLockedUntil(scopeId)).forEach { SecureStore.remove(it) }
    }

    fun verifyPin(scopeId: String, candidatePin: String): PinVerifyResult {
        val remainingLock = getLockoutRemainingSeconds(scopeId)
        if (remainingLock > 0L) return PinVerifyResult.LockedOut(remainingLock)
        val saltB64 = get(keySalt(scopeId))
        val stored = get(keyHash(scopeId))
        if (saltB64.isNullOrBlank() || stored.isNullOrBlank()) return PinVerifyResult.NotSet
        val salt = runCatching { Base64.decode(saltB64) }.getOrNull() ?: return PinVerifyResult.NotSet
        val expected = runCatching { Base64.decode(stored) }.getOrNull() ?: return PinVerifyResult.Invalid(0)
        val candidate = pbkdf2(candidatePin.trim(), salt)
        return if (constantTimeEquals(expected, candidate)) {
            put(keyFailures(scopeId), "0")
            put(keyLockedUntil(scopeId), "0")
            PinVerifyResult.Success
        } else {
            val failures = (get(keyFailures(scopeId))?.toIntOrNull() ?: 0) + 1
            put(keyFailures(scopeId), failures.toString())
            if (failures >= MAX_ATTEMPTS) {
                val penaltyMultiplier = (failures - MAX_ATTEMPTS + 1).coerceAtMost(5)
                val lockoutMs = BASE_LOCKOUT_MS * penaltyMultiplier
                put(keyLockedUntil(scopeId), (clockMs() + lockoutMs).toString())
                PinVerifyResult.LockedOut((lockoutMs + 999L) / 1000L)
            } else {
                PinVerifyResult.Invalid(MAX_ATTEMPTS - failures)
            }
        }
    }

    fun migrateLegacyPlaintextIfNeeded(scopeId: String, legacyPlaintextPin: String?) {
        if (!hasPin(scopeId) && !legacyPlaintextPin.isNullOrBlank() && isValidPinFormat(legacyPlaintextPin)) {
            setPin(scopeId, legacyPlaintextPin)
        }
    }

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray =
        Crypto.pbkdf2Sha256(pin.encodeToByteArray(), salt, PBKDF2_ITERATIONS, 32)

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    private fun keySalt(scopeId: String) = "pin_salt_${sanitizeScope(scopeId)}"
    private fun keyHash(scopeId: String) = "pin_hash_${sanitizeScope(scopeId)}"
    private fun keyFailures(scopeId: String) = "pin_fail_${sanitizeScope(scopeId)}"
    private fun keyLockedUntil(scopeId: String) = "pin_lock_${sanitizeScope(scopeId)}"
    private fun sanitizeScope(scopeId: String) = scopeId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")

    companion object {
        private const val PBKDF2_ITERATIONS = 50_000
        const val MAX_ATTEMPTS = 5
        private const val BASE_LOCKOUT_MS = 30_000L

        fun isValidPinFormat(pin: String): Boolean = pin.length in 4..8 && pin.all { it.isDigit() }
    }
}
