package com.careloop.shared.data

import com.careloop.shared.compat.System

/**
 * Prevents automated brute-force guessing of family invitation codes.
 */
class InviteRateLimiter(
    private val maxFailedAttempts: Int = 5,
    private val baseCooldownMs: Long = 60_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private var failedAttempts = 0
    private var lockedUntilMs = 0L

    fun checkAllowed(): Long {
        val now = clockMs()
        return if (lockedUntilMs > now) ((lockedUntilMs - now + 999L) / 1000L) else 0L
    }

    fun recordFailure(): Long {
        failedAttempts++
        if (failedAttempts >= maxFailedAttempts) {
            val multiplier = (failedAttempts - maxFailedAttempts + 1).coerceAtMost(5)
            val cooldown = baseCooldownMs * multiplier
            lockedUntilMs = clockMs() + cooldown
            return (cooldown + 999L) / 1000L
        }
        return 0L
    }

    fun recordSuccess() {
        failedAttempts = 0
        lockedUntilMs = 0L
    }
}
