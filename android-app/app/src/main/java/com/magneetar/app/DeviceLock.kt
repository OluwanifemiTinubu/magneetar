package com.magneetar.app

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.util.Log

/**
 * The real remote screen lock.
 *
 * Android only lets an app switch the screen off when the app is an ACTIVE
 * device administrator ([DevicePolicyManager.lockNow]). Lost Mode is a
 * different feature: it shows a recovery message to whoever holds the phone.
 * It does not lock anything. The remote `lock` command must call this helper
 * and must never pretend that Lost Mode is a lock.
 *
 * Both command paths (the WebSocket poll in TrackingService and the FCM push
 * in MagneetarMessagingService) call this one function so they cannot drift.
 */
object DeviceLock {
    private const val TAG = "MagneetarLock"

    /** True when this app holds an active device-admin grant. */
    fun isAdminActive(context: Context): Boolean = try {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        dpm.isAdminActive(ComponentName(context, AdminReceiver::class.java))
    } catch (e: Exception) {
        false
    }

    /**
     * Lock the screen now.
     *
     * @return true only when [DevicePolicyManager.lockNow] ran without error.
     *         False means the screen is still on — the caller must send an
     *         honest 'failed' ack instead of 'executed'.
     */
    fun lockNow(context: Context): Boolean = try {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = ComponentName(context, AdminReceiver::class.java)
        if (!dpm.isAdminActive(admin)) {
            Log.w(TAG, "Remote lock refused: Device Admin is not active")
            false
        } else {
            dpm.lockNow()
            Log.i(TAG, "Screen locked by remote command")
            true
        }
    } catch (e: Exception) {
        Log.e(TAG, "lockNow failed: ${e.javaClass.simpleName}: ${e.message}")
        false
    }
}
