package com.focusguard.app.service

import java.util.concurrent.ConcurrentHashMap

/**
 * Shared thread-safe coordinator between FocusAccessibilityService, AppBlockerForegroundService,
 * BlockOverlayActivity, and FloatingTimerOverlayManager to eliminate double-launches and race conditions.
 */
object BlockCooldownTracker {

    private val lastBlockAtMs = ConcurrentHashMap<String, Long>()
    private val temporaryUnlockUntilMs = ConcurrentHashMap<String, Long>()

    @Volatile
    var isFocusGuardForeground: Boolean = false

    @Volatile
    var isOverlayCurrentlyVisible: Boolean = false

    fun grantTemporaryUnlock(packageName: String, durationMs: Long = 5 * 60_000L) {
        temporaryUnlockUntilMs[packageName] = System.currentTimeMillis() + durationMs
    }

    fun isTemporarilyUnlocked(packageName: String): Boolean {
        val until = temporaryUnlockUntilMs[packageName] ?: return false
        if (System.currentTimeMillis() < until) return true
        temporaryUnlockUntilMs.remove(packageName)
        return false
    }

    /**
     * Returns true if a block overlay can be shown for [key] right now, updating its timestamp.
     */
    fun tryAcquireBlockSlot(key: String, cooldownMs: Long = 1600L): Boolean {
        if (isOverlayCurrentlyVisible) return false
        val now = System.currentTimeMillis()
        val prev = lastBlockAtMs[key] ?: 0L
        if (now - prev < cooldownMs) return false
        lastBlockAtMs[key] = now
        return true
    }
}
