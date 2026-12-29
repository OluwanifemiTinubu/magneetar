package com.magneetar.app

import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * The one way to re-arm remote photo and audio capture.
 *
 * A camera|microphone foreground service cannot be started from the
 * background on Android 14+. Starting it directly from a notification
 * action is unreliable: the tap gives an exemption, but the service still
 * may not become foreground while no screen is visible, so the service
 * posts the same "Re-arm" notification again and the tap appears to do
 * nothing (the loop the owner saw).
 *
 * This helper sends the tap to the app itself. The app is visible at that
 * point, so it is a normal foreground start — always allowed. If the
 * camera or microphone grant is missing, the app opens the permission
 * screen instead of failing silently.
 */
object CaptureRearm {

    /** Extra on the launch Intent: the tap came from a re-arm notification. */
    const val EXTRA_REARM_CAPTURE = "rearm_capture"

    private const val REQUEST_CODE = 7

    fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_REARM_CAPTURE, true)
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** True when the phone has both grants the armed capture services need. */
    fun hasCapturePermissions(context: Context): Boolean =
        PermissionHelper.hasCamera(context) && PermissionHelper.hasMic(context)

    /** True when the tap could arm at least the microphone watch. */
    fun hasAudioPermission(context: Context): Boolean = PermissionHelper.hasMic(context)
}
