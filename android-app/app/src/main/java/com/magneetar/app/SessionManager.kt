package com.magneetar.app

import android.content.Context
import android.content.SharedPreferences

/**
 * Session timeout logic plus a small lock-cycle state.
 *
 * Separated from TokenVault so the timeout calculations can be unit-tested
 * without Robolectric or a real SharedPreferences instance.
 *
 * Session lifecycle (Opay/Piggyvest/Kuda research-backed):
 * 1. startSession() → record session start + first interaction
 * 2. recordInteraction() → update last interaction timestamp
 * 3. isSessionExpired(now) → true if idle > 15 minutes
 * 4. isHardTimeout(now) → true if session > 24 hours
 *
 * All methods take explicit timestamps (millis since epoch) instead of
 * reading System.currentTimeMillis(), so tests can inject frozen/future
 * times without mocking the clock.
 */
object SessionManager {


    /** Idle timeout: 15 minutes of inactivity → require biometric re-auth */
    const val IDLE_TIMEOUT_MS = 15 * 60 * 1000L

    /** Hard timeout: 24 hours → require full re-login */
    const val HARD_TIMEOUT_MS = 24 * 60 * 60 * 1000L

    /**
     * Grace after leaving the app: shorter trips (a permission dialog, a quick
     * glance at another app) do not show the lock screen.
     */
    const val BACKGROUND_GRACE_MS = 1_000L

    /**
     * Model A — the bank-app lock-cycle rule:
     *   [locked] is the persisted "this app is locked" mark: set on tap-to-leave,
     *   on every cold start, and by the lock screen until the user authenticates.
     *   [backgroundAt] is a transient "lock screen is currently up" signal: the
     *   lock screen writes it on onStop and clears it on unlock. shouldLockNow
     *   uses it as a transient lock signal when the lock screen is up
     *   (backgroundAt > 0). Once the lock screen has cleared it, a leave longer
     *   than [BACKGROUND_GRACE_MS] locks the unlocked app.
     */
    fun shouldLockNow(
        locked: Boolean,
        backgroundAt: Long,
        now: Long,
        graceMs: Long = BACKGROUND_GRACE_MS,
    ): Boolean {
        if (locked) return true
        // If the lock screen is currently up, it stored its own background_at
        // and is about to clear it on unlock. During that short window the app
        // must still ask again, so treat a present background_at as locked.
        if (backgroundAt > 0L) return true
        // Once the lock screen has cleared background_at (backgroundAt==0), a
        // leave longer than the grace locks the unlocked app. A quick return
        // inside the grace stays open.
        return now - backgroundAt > graceMs
    }

    /**
     * Should the app lock when it returns from the background?
     *
     * @param backgroundAt When the app went to the background (millis), 0 if never
     * @param now Current time (millis)
     * @param graceMs Allowed time away before the lock is required
     */
    fun shouldLockOnReturn(
        backgroundAt: Long,
        now: Long,
        graceMs: Long = BACKGROUND_GRACE_MS,
    ): Boolean {
        if (backgroundAt == 0L) return false
        return now - backgroundAt > graceMs
    }

    /**
     * Persist the moment the app stopped being top resumed in a preference
     * the lock screen itself can read and clear, so the cycle is self-
     * contained even when the process is killed between the two.
     */
    private const val KEY_BACKGROUND_AT = "lock_background_at"

    internal fun recordBackgroundAt(context: Context) {
        with(context.getSharedPreferences(KEY_BACKGROUND_AT, Context.MODE_PRIVATE).edit()) {
            putLong(KEY_BACKGROUND_AT, System.currentTimeMillis())
            apply()
        }
    }

    internal fun clearBackgroundAt(context: Context) {
        with(context.getSharedPreferences(KEY_BACKGROUND_AT, Context.MODE_PRIVATE).edit()) {
            remove(KEY_BACKGROUND_AT)
            apply()
        }
    }

    /**
     * Check if the session has timed out due to inactivity.
     *
     * @param lastInteraction Timestamp of last user interaction (millis)
     * @param now Current time (millis)
     * @return true if idle time exceeds [IDLE_TIMEOUT_MS]
     */
    fun isSessionExpired(lastInteraction: Long, now: Long): Boolean {
        if (lastInteraction == 0L) return false // First launch, no timeout yet
        return now - lastInteraction > IDLE_TIMEOUT_MS
    }

    /**
     * Check if the hard timeout has been exceeded.
     *
     * @param sessionStart Timestamp when the session began (millis)
     * @param now Current time (millis)
     * @return true if session duration exceeds [HARD_TIMEOUT_MS]
     */
    fun isHardTimeout(sessionStart: Long, now: Long): Boolean {
        if (sessionStart == 0L) return false // First launch, no timeout yet
        return now - sessionStart > HARD_TIMEOUT_MS
    }

    /**
     * Determine the timeout action needed based on current state.
     *
     * @param sessionStart When the session started (millis), 0 if none
     * @param lastInteraction Last user interaction (millis), 0 if none
     * @param now Current time (millis)
     * @return TimeoutAction indicating what the UI should do
     */
    fun resolveTimeoutAction(
        sessionStart: Long,
        lastInteraction: Long,
        now: Long,
    ): TimeoutAction {
        // Hard timeout takes priority over idle timeout
        if (isHardTimeout(sessionStart, now)) {
            return TimeoutAction.FORCE_RELOGIN
        }
        if (isSessionExpired(lastInteraction, now)) {
            return TimeoutAction.BIOMETRIC_REAUTH
        }
        return TimeoutAction.NONE
    }

    enum class TimeoutAction {
        /** No timeout — continue as normal */
        NONE,
        /** Idle timeout — require biometric presence check */
        BIOMETRIC_REAUTH,
        /** Hard timeout — force full re-login (clear tokens) */
        FORCE_RELOGIN,
    }
}
