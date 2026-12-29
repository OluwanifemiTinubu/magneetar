package com.magneetar.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.provider.Settings
import android.hardware.camera2.*
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.*
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Persistent ARMED evidence-capture foreground service (type camera|microphone).
 *
 * DESIGN — Android 14/15 foreground-service type rules make this the ONLY
 * shape that works for remote capture:
 *
 *  1. A camera/microphone FGS cannot be STARTED from the background on
 *     Android 14+ (targetSdk 34/35) — the CAMERA/RECORD_AUDIO while-in-use
 *     permissions aren't "active" unless the app is visible or already holds
 *     a camera|mic FGS. Running a `location` FGS (TrackingService) is NOT an
 *     exemption (contrary to the old claim in this file). A remote
 *     "capture now" that tries `startForegroundService()` from a locked
 *     screen therefore throws ForegroundServiceStartNotAllowedException.
 *
 *  2. The working pattern (used by Prey/Cerberus) is an ARM WATCH: the
 *     camera|microphone FGS is started ONCE from a foreground context (the
 *     app being open — HomeActivity) or a notification-action tap (which
 *     grants the background-start exemption). While it is alive, remote
 *     triggers just command the ALREADY-RUNNING service — no background
 *     start is ever needed. The "theft protection armed" notification is the
 *     honest, transparent price of that sensor authority.
 *
 *  3. If the armed service dies (OEM killer, reboot, force-stop), a
 *     "Tap to re-arm" notification is posted (from TrackingService or
 *     BootReceiver) — the tap grants the exemption and restarts this service.
 *     Until then, capture stays honestly unavailable and commands ack
 *     'failed' instead of lying.
 *
 * Started via ContextCompat.startForegroundService (foreground contexts) with
 * ACTION_ARM, or a plain startService with ACTION_CAPTURE_* (service already
 * foreground). Stays armed; captures on demand.
 */
class MediaCaptureService : Service() {

    companion object {
        private const val TAG = "MagneetarCapture"
        private const val CHANNEL_ID = "mt_capture"
        private const val CHANNEL_ID_REARM = "mt_rearm"
        private const val NOTIF_ID = 3
        private const val REARM_NOTIF_ID = 8
        private const val CAMERA_CAPTURE_TIMEOUT_MS = 45_000L
        /** Light-gathering delay between session configure and shutter. */
        private const val CAMERA_SETTLE_MS = 1200L
        private const val AUDIO_CAPTURE_MS = 30_000L  // 30 seconds for better ambient capture
        private val JSON = "application/json".toMediaType()
        private val SERVER = BuildConfig.SERVER_URL
        private val DEVICE_KEY = BuildConfig.DEVICE_KEY

        // Actions — ARM/DISARM from foreground contexts, CAPTURE_* from the
        // already-running armed service (plain startService is safe then).
        const val ACTION_ARM = "com.magneetar.app.action.ARM"
        const val ACTION_DISARM = "com.magneetar.app.action.DISARM"
        const val ACTION_CAPTURE_PHOTO = "com.magneetar.app.action.CAPTURE_PHOTO"
        const val ACTION_CAPTURE_PHOTO_FRONT = "com.magneetar.app.action.CAPTURE_PHOTO_FRONT"
        const val ACTION_CAPTURE_AUDIO = "com.magneetar.app.action.CAPTURE_AUDIO"

        const val EXTRA_COMMAND_ID = "command_id"
        const val EXTRA_COMMAND = "command"

        private const val PREF_ARMED = "capture_armed"
        private const val PREF_ARM_ERROR = "capture_arm_error"

        /**
         * Why the last arm attempt failed, or null when there is no failure.
         * The Home screen shows this, so the owner sees the real reason
         * instead of an "Off" state with no explanation.
         */
        @JvmStatic
        fun lastArmError(context: Context): String? =
            context.getSharedPreferences("mt", Context.MODE_PRIVATE)
                .getString(PREF_ARM_ERROR, "")?.takeIf { it.isNotEmpty() }

        /** True while this service runs in the armed (camera|mic FGS) state. */
        @Volatile
        var isArmed: Boolean = false
            private set

        /**
         * Command ids currently being captured, shared with TrackingService.
         *
         * TrackingService's command poll runs every 10s while a capture can
         * take up to 45s, and the server keeps a command 'pending' until the
         * ack lands. Without this cross-service set, the poll would re-fetch
         * a still-capturing command and spawn duplicate captures (which on
         * many devices fail outright — camera busy). The capture service
         * registers the id on start and removes it only after the ack POST.
         */
        @JvmStatic
        val activeCaptureIds = Collections.synchronizedSet(mutableSetOf<Int>())

        /** True when the owner had armed capture before this process died. */
        @JvmStatic
        fun wasArmedBeforeRestart(context: Context): Boolean =
            context.getSharedPreferences("mt", Context.MODE_PRIVATE).getBoolean(PREF_ARMED, false)

        /**
         * Post the "Tap to re-arm" notification. The tap is a user action on
         * a notification, which Android grants as a background-start
         * exemption — the only stock-Android way to bring the camera|mic FGS
         * back from a dead state.
         */
        @JvmStatic
        fun postRearmNotification(context: Context) {
            try {
                // This is called from BootReceiver / TrackingService, possibly
                // in a process where this service's onCreate() never ran — so
                // the channel MUST exist here or the notification is silently
                // dropped on API 26+ (re-creating an existing channel is a
                // harmless no-op-ish update).
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val nm0 = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm0.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_ID_REARM, "Re-arm protection",
                            NotificationManager.IMPORTANCE_HIGH
                        ).apply {
                            setShowBadge(false)
                            enableLights(false)
                            enableVibration(true)
                            setDescription("Tap to re-arm remote photo & audio capture")
                        }
                    )
                }
                // The tap opens the app, not the service. Only a visible app
                // can start a camera|microphone foreground service on
                // Android 14+; a background start failed, re-posted this
                // notification and looped. See CaptureRearm.
                val rearmPi = CaptureRearm.pendingIntent(context)
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                mgr.notify(
                    REARM_NOTIF_ID,
                    NotificationCompat.Builder(context, CHANNEL_ID_REARM)
                        .setSmallIcon(R.drawable.ic_stat_magneetar)
                        .setContentTitle("Magneetar — theft protection off")
                        .setContentText("Tap to re-arm remote photo & audio capture")
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                        .setContentIntent(rearmPi)
                        .setAutoCancel(true)
                        .addAction(0, "Re-arm", rearmPi)
                        .build()
                )
            } catch (_: Exception) { /* notifications are best-effort */ }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        // A 30 s 16 kHz clip is ~1.28 MB as base64. A slow mobile link needs
        // more than the old 30 s; a timed-out upload used to be retried with
        // a fresh 30 s recording, which is the start/stop loop the owner saw.
        .writeTimeout(120, TimeUnit.SECONDS)
        // Same at-most-once contract as TrackingService: a connection that dies
        // after the server processed the upload must NOT be transparently
        // re-sent (OkHttp default retryOnConnectionFailure=true would POST the
        // identical evidence twice → duplicate media rows). The capture ack
        // layer is the recovery path, not a silent body resend.
        .retryOnConnectionFailure(false)
        .build()

    // Auth state (device tokens are persisted by TrackingService on register;
    // we read them so a capture can authenticate even if this service
    // started after a process restart).
    @Volatile private var accessToken: String? = null
    @Volatile private var refreshToken: String? = null

    override fun onCreate() {
        super.onCreate()
        accessToken = prefs().getString("access_token", "")?.takeIf { it.isNotEmpty() }
        refreshToken = prefs().getString("refresh_token", "")?.takeIf { it.isNotEmpty() }
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_ARM
        when (action) {
            ACTION_DISARM -> {
                disarm()
                return START_NOT_STICKY
            }
            ACTION_CAPTURE_PHOTO, ACTION_CAPTURE_PHOTO_FRONT, ACTION_CAPTURE_AUDIO -> {
                // Defensive: if a capture arrives while this service is not
                // foreground (e.g. race with TrackingService's guard), we must
                // startForeground within 5s. On Android 14+ a background
                // camera/mic start throws — caught below, ack stays honest.
                if (!isArmed) {
                    try {
                        startForegroundCompat("Capturing evidence…")
                    } catch (e: Exception) {
                        Log.e(TAG, "Cannot foreground camera/mic FGS from background: ${e.message}")
                        val commandId = intent?.getIntExtra(EXTRA_COMMAND_ID, -1) ?: -1
                        if (commandId > 0) {
                            scope.launch { ackCommand(commandId, "failed") }
                        }
                        postRearmNotification(this)
                        // This was a plain startService (not foreground) that
                        // failed to become an FGS — stop it so a background
                        // service doesn't linger.
                        stopSelf(startId)
                        return START_NOT_STICKY
                    }
                }
                val commandId = intent?.getIntExtra(EXTRA_COMMAND_ID, -1) ?: -1
                val command = intent?.getStringExtra(EXTRA_COMMAND) ?: ""
                if (commandId > 0) activeCaptureIds.add(commandId)
                scope.launch { runCapture(action, command, commandId) }
                return START_STICKY
            }
            else -> { // ACTION_ARM (or anything else) arms the watch
                arm()
                return START_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?) = null

    override fun onDestroy() {
        super.onDestroy()
        // The service was stopped (OEM kill, force-stop, system reclaim).
        // Keep the armed preference so BootReceiver/TrackingService can post
        // the re-arm prompt — but only if this was NOT an explicit disarm.
        if (isArmed) {
            // Was armed and got killed — remember to prompt to re-arm.
            prefs().edit().putBoolean(PREF_ARMED, true).apply()
            isArmed = false
        }
        scope.cancel()
    }

    // ── Arming / Disarming ─────────────────────────────────────────────────

    private fun prefs() = getSharedPreferences("mt", Context.MODE_PRIVATE)

    /**
     * Enter the armed state: startForeground with the camera|microphone type
     * flags (what makes sensor access legal while the screen is locked).
     * MUST be called from a foreground context or a notification action —
     * a background call throws SecurityException on Android 14+.
     */
    private fun arm() {
        if (isArmed) return
        try {
            startForegroundCompat("Theft protection armed — remote capture ready")
            isArmed = true
            prefs().edit().putBoolean(PREF_ARMED, true).remove(PREF_ARM_ERROR).apply()
            // Dismiss any stale re-arm prompt.
            try { getSystemService(NotificationManager::class.java).cancel(REARM_NOTIF_ID) } catch (_: Exception) {}
            Log.i(TAG, "Armed — camera|microphone FGS active")
        } catch (e: SecurityException) {
            // Camera/mic permission missing or granted "only while using the
            // app" — Android refuses the camera|mic FGS type. Tell the user
            // exactly what to fix instead of failing silently, and remove the
            // "Re-arm" prompt: leaving it there made the tap look like a loop
            // that never changed anything.
            isArmed = false
            Log.e(TAG, "Cannot arm: camera/mic permission not fully granted: ${e.message}")
            prefs().edit()
                .putString(PREF_ARM_ERROR, e.message ?: "Camera or microphone is not allowed")
                .apply()
            try { getSystemService(NotificationManager::class.java).cancel(REARM_NOTIF_ID) } catch (_: Exception) {}
            notifyArmBlocked()
        } catch (e: Exception) {
            isArmed = false
            Log.e(TAG, "Cannot arm: ${e.message}")
            prefs().edit()
                .putString(PREF_ARM_ERROR, e.message ?: "The capture service did not start")
                .apply()
        }
    }

    private fun disarm() {
        isArmed = false
        prefs().edit().putBoolean(PREF_ARMED, false).apply()
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {}
        stopSelf()
        Log.i(TAG, "Disarmed")
    }

    // ── Foreground / Notification ─────────────────────────────────────────

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID, "Evidence Capture",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(false)
                    setDescription("Remote photo & audio evidence capture")
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID_REARM, "Re-arm protection",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(true)
                    setDescription("Tap to re-arm remote photo & audio capture")
                }
            )
        }
    }

    private fun buildNotification(text: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Magneetar")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_magneetar)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setOngoing(true)
            .build()

    private fun updateNotification(text: String) {
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
        } catch (_: Exception) {}
    }

    /**
     * Start foreground WITH the camera|microphone type flags. On API 29+ this
     * is what makes camera/mic access legal while backgrounded; on older
     * versions ServiceCompat falls back to the plain two-arg startForeground.
     */
    // Lint false positive (AGP 8.10.1, play flavor only): the merged manifest
    // declares android:foregroundServiceType="camera|microphone" on
    // MediaCaptureService, but the play overlay's tools:node="remove" trips the
    // ForegroundServiceType check. Sideload variants lint clean with identical
    // code + manifest; runtime is unaffected (type flags passed on API 29+).
    @android.annotation.SuppressLint("ForegroundServiceType")
    private fun startForegroundCompat(text: String) {
        val notif = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun openAppSettingsPendingIntent(): PendingIntent {
        return PendingIntent.getActivity(
            this, 0,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
            PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Posted when arming fails because Camera/Mic aren't fully granted.
     * Tapping it opens the app's permission screen, where the grants Live
     * in one place (App info alone cannot grant camera "all the time").
     */
    private fun notifyArmBlocked() {
        try {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // Camera has only Allow / Don't allow; only the microphone has
            // "Allow all the time". Asking for the impossible confused people.
            val msg = "Allow Camera, and set Microphone to \"Allow all the time\", " +
                "to capture while the screen is locked. Tap to fix this."
            mgr.notify(
                REARM_NOTIF_ID + 1,
                NotificationCompat.Builder(this, CHANNEL_ID_REARM)
                    .setContentTitle("Magneetar capture unavailable")
                    .setContentText(msg)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(msg))
                    .setSmallIcon(R.drawable.ic_stat_magneetar)
                    .setContentIntent(CaptureRearm.pendingIntent(this))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .build()
            )
        } catch (_: Exception) {}
    }

    // ── Capture pipeline (armed service, on demand) ─────────────────────────

    private suspend fun runCapture(action: String, command: String, commandId: Int) {
        var ok = false
        var captureFailureReason: String? = null
        try {
            updateNotification("Capturing evidence…")
            try {
                when (action) {
                    ACTION_CAPTURE_PHOTO -> {
                        capturePhoto()
                        ok = true
                    }
                    ACTION_CAPTURE_PHOTO_FRONT -> {
                        capturePhotoFront()
                        ok = true
                    }
                    ACTION_CAPTURE_AUDIO -> {
                        captureAudio()
                        ok = true
                    }
                    else -> Log.w(TAG, "Unknown capture action: $action")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Capture failed (camera denied/busy, mic muted, timeout…).
                // Ack 'failed' so the dashboard shows the truth instead of
                // a fake 'executed' with no evidence ever arriving — and
                // carry the reason (muted mic / blocked camera / permission)
                // so the dashboard isn't a bare red FAILED.
                Log.e(TAG, "Capture '$command' failed: ${e.message}", e)
                captureFailureReason = e.message?.take(240)
                // Tell the user WHY and what to do — the #1 cause is Camera/Mic
                // granted "Only while using the app", which Android enforces as
                // CAMERA_DISABLED / a muted mic while Magneetar is backgrounded.
                notifyCaptureBlocked(command, e)
            }
            // Honest ack — executed only when the media upload completed. A
            // failed capture carries its failure reason so the dashboard shows
            // WHY (e.g. "Microphone muted — set to Allow all the time")
            // instead of a bare red FAILED with no explanation.
            if (commandId > 0) {
                ackCommand(commandId, if (ok) "executed" else "failed", captureFailureReason)
            }
        } finally {
            // Release the shared in-flight guard unconditionally — even a
            // cancelled scope (service destroyed mid-capture) must not
            // leave the id stuck, or TrackingService would skip a still-
            // pending command forever (stale-guard hang).
            try { activeCaptureIds.remove(commandId) } catch (e: Exception) {}
            if (isArmed) updateNotification("Theft protection armed — remote capture ready")
        }
        // Intentionally NO stopSelf() here — this is the persistent armed
        // watch, not an on-demand one-shot.
    }

    // ── Camera (Rear & Front share one capture path) ───────────────────────

    /** Capture a still from the requested lens (back or front). */
    private suspend fun capturePhoto() {
        captureFromLens(CameraCharacteristics.LENS_FACING_BACK, 1280, 720, "CameraThread")
    }

    private suspend fun capturePhotoFront() {
        // No front camera? Fall back to the rear lens so the operator still
        // gets evidence instead of a silent nothing.
        val frontId = cameraIdForLens(CameraCharacteristics.LENS_FACING_FRONT)
        if (frontId == null) {
            captureFromLens(CameraCharacteristics.LENS_FACING_BACK, 1280, 720, "CameraThread")
        } else {
            captureFromLens(CameraCharacteristics.LENS_FACING_FRONT, 640, 480, "CameraFrontThread")
        }
    }

    private fun cameraIdForLens(facing: Int): String? {
        return try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.LENS_FACING) == facing) return id
            }
            null
        } catch (e: Exception) { null }
    }

    /**
     * Camera2 still capture: open the lens, configure an ImageReader JPEG
     * surface, capture one frame, upload it. Runs entirely off the main
     * thread; the deferred is completed from camera callbacks.
     *
     * CAMERA permission is requested at runtime in PermissionsActivity before
     * the service can ever be armed (capture commands require an onboarded,
     * permission-granted device), and openCamera is additionally wrapped in
     * try/catch below — a SecurityException surfaces as an honest 'failed'
     * ack, never a crash.
     */
    @android.annotation.SuppressLint("MissingPermission")
    /**
     * Only one camera session may exist at a time. Two commands that arrive
     * together used to configure two sessions, and the second one failed with
     * CAMERA_ERROR … Function not implemented (-38) on the SM-A037F.
     */
    private val cameraLock = Mutex()

    /**
     * Pick a JPEG size the camera actually supports.
     *
     * Hard-coded sizes are not safe: the SM-A037F front camera rejects
     * 640x480 at stream configuration with -38. Prefer the largest size that
     * fits the requested box, else the smallest available.
     */
    private fun supportedJpegSize(cameraId: String, wantW: Int, wantH: Int): Pair<Int, Int> {
        val fallback = wantW to wantH
        return try {
            val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val map = manager.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(android.graphics.ImageFormat.JPEG)?.toList() ?: return fallback
            if (sizes.isEmpty()) return fallback
            val fitting = sizes.filter { it.width <= wantW && it.height <= wantH }
            val chosen = fitting.maxByOrNull { it.width * it.height }
                ?: sizes.minByOrNull { it.width * it.height }
            if (chosen == null) fallback else chosen.width to chosen.height
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * True when the JPEG is essentially black — no usable picture.
     *
     * Measured live on the SM-A037F: a failed capture is a pure black frame
     * (mean 0-1, max 13), which is useless as evidence. The cause is either a
     * covered lens or a camera pipeline that never started, so the caller
     * retries once and then reports the truth instead of uploading a black
     * image as if it were evidence.
     */
    private fun isBlackFrame(bytes: ByteArray): Boolean {
        return try {
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 16 }
            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                ?: return false
            var sum = 0L
            var maxLuma = 0
            val w = bmp.width
            val h = bmp.height
            val row = IntArray(w)
            for (y in 0 until h) {
                bmp.getPixels(row, 0, w, 0, y, w, 1)
                for (px in row) {
                    val luma = ((px shr 16 and 0xFF) * 299 + (px shr 8 and 0xFF) * 587 + (px and 0xFF) * 114) / 1000
                    sum += luma
                    if (luma > maxLuma) maxLuma = luma
                }
            }
            bmp.recycle()
            val count = (w * h).coerceAtLeast(1)
            val mean = sum / count
            Log.i(TAG, "Frame brightness mean=$mean max=$maxLuma")
            maxLuma <= 16 || mean < 2
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun captureFromLens(facing: Int, wantWidth: Int, wantHeight: Int, threadName: String) {
        cameraLock.withLock {
            var bytes = captureFromLensLocked(facing, wantWidth, wantHeight, threadName)
            if (isBlackFrame(bytes)) {
                Log.w(TAG, "Black frame from camera — one retry with a fresh warm-up")
                bytes = captureFromLensLocked(facing, wantWidth, wantHeight, threadName)
                if (isBlackFrame(bytes)) {
                    throw IllegalStateException(
                        "Camera returned a black frame — the lens may be covered"
                    )
                }
            }
            uploadMedia("photo", bytes, lastLat(), lastLng())
        }
    }

    private suspend fun captureFromLensLocked(facing: Int, wantWidth: Int, wantHeight: Int, threadName: String): ByteArray {
        var camera: CameraDevice? = null
        var reader: android.media.ImageReader? = null
        var handlerThread: HandlerThread? = null
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            var cameraId = cameraIdForLens(facing)
            if (cameraId == null) {
                // Requested lens missing — any camera is better than nothing.
                cameraId = cameraManager.cameraIdList.firstOrNull()
                    ?: throw IllegalStateException("No camera available on this device")
            }

            // Ask the camera for a size it supports instead of trusting the
            // caller's request (front camera on SM-A037F rejects 640x480).
            val (width, height) = supportedJpegSize(cameraId, wantWidth, wantHeight)
            Log.i(TAG, "Capturing with camera $cameraId at ${width}x$height")

            handlerThread = HandlerThread(threadName).also { it.start() }
            val handler = Handler(handlerThread.looper)
            reader = android.media.ImageReader.newInstance(width, height, android.graphics.ImageFormat.JPEG, 2)
            val deferred = CompletableDeferred<ByteArray>()
            // Warm-up frames from the repeating preview request arrive on the
            // same reader; only the frame requested after the shutter counts.
            val stillRequested = java.util.concurrent.atomic.AtomicBoolean(false)

            reader.setOnImageAvailableListener({ r ->
                val image = r.acquireLatestImage()
                if (image == null) {
                    deferred.completeExceptionally(Exception("No image captured"))
                    return@setOnImageAvailableListener
                }
                try {
                    if (!stillRequested.get()) return@setOnImageAvailableListener
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    deferred.complete(bytes)
                } finally {
                    image.close()
                }
            }, handler)

            cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(opened: CameraDevice) {
                    camera = opened
                    try {
                        opened.createCaptureSession(
                            listOf(reader!!.surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    try {
                                        // Run a repeating PREVIEW first. A still
                                        // capture with no prior preview frame
                                        // comes back BLACK (mean 0, max 3 —
                                        // measured on the SM-A037F, MediaTek
                                        // HAL): the sensor pipeline never
                                        // started. Preview frames warm it up
                                        // and drive auto-exposure.
                                        val preview = opened.createCaptureRequest(
                                            CameraDevice.TEMPLATE_PREVIEW
                                        ).apply { addTarget(reader!!.surface) }
                                        session.setRepeatingRequest(preview.build(), null, handler)

                                        handler.postDelayed({
                                            try {
                                                val still = opened.createCaptureRequest(
                                                    CameraDevice.TEMPLATE_STILL_CAPTURE
                                                ).apply { addTarget(reader!!.surface) }
                                                stillRequested.set(true)
                                                session.capture(still.build(), null, handler)
                                                session.stopRepeating()
                                            } catch (e: Exception) {
                                                deferred.completeExceptionally(e)
                                            }
                                        }, CAMERA_SETTLE_MS)
                                    } catch (e: Exception) {
                                        deferred.completeExceptionally(e)
                                    }
                                }
                                override fun onConfigureFailed(session: CameraCaptureSession) {
                                    deferred.completeExceptionally(Exception("Camera config failed"))
                                }
                            },
                            handler
                        )
                    } catch (e: Exception) {
                        deferred.completeExceptionally(e)
                    }
                }
                override fun onDisconnected(opened: CameraDevice) {
                    opened.close()
                    deferred.completeExceptionally(Exception("Camera disconnected"))
                }
                override fun onError(opened: CameraDevice, error: Int) {
                    opened.close()
                    deferred.completeExceptionally(Exception("Camera error $error"))
                }
            }, handler)

            return withTimeout(CAMERA_CAPTURE_TIMEOUT_MS) { deferred.await() }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            throw IllegalStateException("Camera capture timed out", e)
        } finally {
            try { reader?.close() } catch (e: Exception) {}
            try { camera?.close() } catch (e: Exception) {}
            try { handlerThread?.quitSafely() } catch (e: Exception) {}
        }
    }

    // ── Audio ───────────────────────────────────────────────────────────────

    /**
     * One microphone source + rate to try.
     *
     * Capture uses AudioRecord (not MediaRecorder) so the app can measure the
     * real level and apply gain. A MediaRecorder clip keeps the mic's own gain:
     * a quiet room then plays back at about -48 dB and the owner hears nothing
     * but hiss (measured on the owner's phone, 2026-12-26).
     *
     * 16 kHz mono is deliberate: speech is fully intelligible (telephone
     * quality), and the clip is 960 KB for 30 s instead of 2.6 MB. The old
     * 44.1 kHz clip took so long to upload on a mobile link that the 30 s
     * write timeout fired, the upload was treated as a failure, and the next
     * config recorded ANOTHER 30 s — the "starts, stops, loops" bug.
     *
     * The cascade only runs when a source produces NO samples at all. Once a
     * source delivers audio, that clip is processed and uploaded exactly once.
     */
    private class AudioCaptureConfig(
        val source: Int,
        val sampleRate: Int,
        val label: String,
    )

    /** The chosen source delivered no samples — try the next source. */
    private class AudioSourceUnavailable(message: String) : Exception(message)

    @android.annotation.SuppressLint("MissingPermission")
    private suspend fun captureAudio() {
        // Ensure cache directory exists
        val cacheDirPath = cacheDir.absolutePath
        Log.i(TAG, "Cache directory: $cacheDirPath")

        // Try multiple storage locations as fallback
        val possibleLocations = listOf(
            cacheDir,
            filesDir,
            getExternalFilesDir(null) ?: filesDir,
            File("/sdcard/Android/data/$packageName/cache")
        )

        var file: File? = null
        for (dir in possibleLocations) {
            try {
                if (!dir.exists()) {
                    dir.mkdirs()
                    Log.i(TAG, "Created directory: ${dir.absolutePath}")
                }
                val testFile = File(dir, "mt_test_${System.currentTimeMillis()}")
                if (testFile.createNewFile()) {
                    testFile.delete()
                    file = File(dir, "mt_audio_${System.currentTimeMillis()}.wav")
                    Log.i(TAG, "Using writable location: ${dir.absolutePath}")
                    break
                }
            } catch (e: Exception) {
                Log.w(TAG, "Cannot use ${dir.absolutePath}: ${e.message}")
            }
        }

        if (file == null) {
            throw IllegalStateException("Cannot find writable storage for audio capture")
        }

        Log.i(TAG, "Audio capture file: ${file.absolutePath}")

        // Fallback chain for a source that yields NO samples. A source that
        // delivers audio ends the chain immediately — the clip is uploaded
        // once, so the command no longer runs in a start/stop loop.
        val configs = listOf(
            // Preferred: the camera audio path. It applies the phone's own
            // automatic gain, so a quiet room arrives at a usable level.
            AudioCaptureConfig(MediaRecorder.AudioSource.CAMCORDER, 16_000, "camcorder-16k"),
            // Fallback: plain mic = widest pickup of the room.
            AudioCaptureConfig(MediaRecorder.AudioSource.MIC, 16_000, "mic-16k"),
            // Fallback: raw mic path with no OS processing at all.
            AudioCaptureConfig(MediaRecorder.AudioSource.UNPROCESSED, 16_000, "unprocessed-16k"),
            // Fallback: voice-tuned path (some devices expose only this one).
            AudioCaptureConfig(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16_000, "voice-16k"),
            // Last resort: a rare device that rejects 16 kHz still records at
            // the phone's native rate. One clip only — no retry after audio.
            AudioCaptureConfig(MediaRecorder.AudioSource.MIC, 44_100, "mic-44k"),
        )

        var lastFailure: Exception? = null
        for (cfg in configs) {
            val attemptFile = File(file.parentFile, "mt_audio_${System.currentTimeMillis()}.wav")
            try {
                captureAudioWithConfig(attemptFile, cfg)
                return  // success — uploaded and acked by the caller
            } catch (e: AudioSourceUnavailable) {
                Log.w(TAG, "Audio source '${cfg.label}' unavailable: ${e.message}")
                lastFailure = e
            } finally {
                try { if (attemptFile.exists()) attemptFile.delete() } catch (_: Exception) {}
            }
            // Any other exception (upload rejected, muted mic) is NOT fixed by
            // another source, so it propagates and the command acks 'failed'.
        }
        throw lastFailure ?: IllegalStateException("Audio capture failed")
    }

    /**
     * Record one clip with one config.
     *
     * Throws [AudioSourceUnavailable] when the source never delivers a sample
     * (the only reason to try another source). A source that delivers audio is
     * recorded once and uploaded; a failure after that point is final.
     */
    @android.annotation.SuppressLint("MissingPermission")
    private suspend fun captureAudioWithConfig(file: File, cfg: AudioCaptureConfig) {
        val minBuf = AudioRecord.getMinBufferSize(
            cfg.sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) throw AudioSourceUnavailable("no mic buffer (${cfg.label})")
        val blockBytes = (cfg.sampleRate / 50) * 2      // 20 ms of 16-bit mono
        var record: AudioRecord? = null
        val pcm = ByteArrayOutputStream()
        try {
            record = AudioRecord(
                cfg.source, cfg.sampleRate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuf * 2, blockBytes * 8)
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                throw AudioSourceUnavailable("mic unavailable (${cfg.label})")
            }
            record.startRecording()
            Log.i(TAG, "Audio capture started (${cfg.label})")

            val block = ByteArray(blockBytes)
            val startedMs = SystemClock.elapsedRealtime()

            // Probe: a source that yields no samples in 500 ms is not routed
            // on this phone. Move to the next source NOW instead of recording
            // a full empty window (that wait made the command loop for 4 min).
            var probeBytes = 0
            while (SystemClock.elapsedRealtime() - startedMs < 500) {
                val read = record.read(block, 0, block.size)
                if (read > 0) {
                    pcm.write(block, 0, read)
                    probeBytes += read
                } else {
                    delay(5)
                }
            }
            if (probeBytes == 0) {
                Log.w(TAG, "Audio source '${cfg.label}' produced no samples")
                try { record.stop() } catch (_: Exception) {}
                record.release()
                record = null
                throw AudioSourceUnavailable("no samples (${cfg.label})")
            }

            while (SystemClock.elapsedRealtime() - startedMs < AUDIO_CAPTURE_MS) {
                val read = record.read(block, 0, block.size)
                if (read > 0) pcm.write(block, 0, read) else delay(5)
            }
            try { record.stop() } catch (_: Exception) {}
            record.release()
            record = null

            // Drop the first 300 ms: a source with its own gain control needs
            // a moment to settle, and the loudest hiss sits in that lead-in.
            val raw = trimLeadIn(pcm.toByteArray(), cfg.sampleRate)
            val peak = peakOf(raw)
            Log.i(TAG, "Audio capture complete (${cfg.label}): raw peak=$peak, bytes=${raw.size}")
            if (raw.isEmpty()) throw IllegalStateException("No audio captured (${cfg.label})")
            if (peak == 0) {
                throw IllegalStateException(
                    "Microphone returned digital silence — set Microphone to " +
                        "\"Allow all the time\" (Settings → Magneetar → Permissions)."
                )
            }

            // 1. Remove mains hum and handling rumble (4th order, ~170 Hz).
            val filtered = highPass(highPass(raw, cfg.sampleRate), cfg.sampleRate)
            // 2. Fade the steady room hiss between speech. Without this, the
            //    lift of a quiet clip turned the empty first half of the
            //    owner's clip into audible noise (measured 2026-12-26).
            val gated = noiseGate(filtered, cfg.sampleRate)
            val gatedPeak = peakOf(gated)
            Log.i(TAG, "Audio filtered (raw peak $peak → $gatedPeak)")

            // 3. Lift speech to a normal listening level (max 8×, no clipping).
            val gain = normalizationGain(gatedPeak)
            Log.i(TAG, "Audio gain x$gain (peak $gatedPeak → ${(gatedPeak * gain).toInt().coerceAtMost(32767)}/32767)")
            writeWav(file, applyGain(gated, gain), cfg.sampleRate)

            if (!file.exists()) {
                throw IllegalStateException("Audio file not found after recording: ${file.absolutePath}")
            }
            if (file.length() <= 44L) {
                throw IllegalStateException("Audio file is empty after recording")
            }

            Log.i(TAG, "Audio file size: ${file.length()} bytes")
            uploadMedia("audio", file.readBytes(), lastLat(), lastLng())
        } finally {
            try { record?.release() } catch (_: Exception) {}
        }
    }

    /** Drop the first 300 ms of 16-bit little-endian [pcm]. */
    private fun trimLeadIn(pcm: ByteArray, sampleRate: Int): ByteArray {
        val drop = minOf(pcm.size, (sampleRate / 1000) * 300 * 2)
        return if (drop <= 0) pcm else pcm.copyOfRange(drop, pcm.size)
    }

    /**
     * Soft noise gate over 20 ms frames.
     *
     * The noise floor is the 20th percentile of the frame levels; a frame
     * more than ~8 dB above it counts as sound and passes at full level, and
     * the frames in between fade to 8%. Gain changes are smoothed so the gate
     * never clicks. This keeps speech, traffic and voices, and quiets the
     * steady hiss of an empty room instead of amplifying it.
     */
    private fun noiseGate(pcm: ByteArray, sampleRate: Int): ByteArray {
        val frame = maxOf(1, sampleRate / 50)        // 20 ms in samples
        val frames = pcm.size / 2 / frame
        if (frames < 4) return pcm

        val rms = DoubleArray(frames)
        var i = 0
        for (f in 0 until frames) {
            var sum = 0.0
            for (k in 0 until frame) {
                val s = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xff)).toShort().toInt()
                sum += s.toDouble() * s
                i += 2
            }
            rms[f] = Math.sqrt(sum / frame)
        }
        val sorted = rms.copyOf().also { it.sort() }
        val floor = sorted[(frames * 0.2).toInt().coerceIn(0, frames - 1)]
        val threshold = maxOf(floor * 2.5, 24.0)

        // Per-frame gain, smoothed so the gate never clicks (fast open,
        // slow close).
        val gains = DoubleArray(frames)
        var g = 1.0
        for (f in 0 until frames) {
            val target = if (rms[f] > threshold) 1.0 else 0.08
            g += (target - g) * if (target > g) 0.5 else 0.15
            gains[f] = g
        }

        val out = ByteArray(pcm.size)
        i = 0
        while (i + 1 < pcm.size) {
            // Gain by frame; a trailing partial frame stays at full level.
            val f = i / (frame * 2)
            val gv = if (f < frames) gains[f] else 1.0
            val s = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xff)).toShort().toInt()
            val v = (s * gv).toInt().coerceIn(-32768, 32767)
            out[i] = (v and 0xff).toByte()
            out[i + 1] = ((v shr 8) and 0xff).toByte()
            i += 2
        }
        return out
    }

    /** Highest absolute sample in 16-bit little-endian [pcm]. */
    private fun peakOf(pcm: ByteArray): Int {
        var peak = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xff)).toShort().toInt()
            val amp = kotlin.math.abs(sample)
            if (amp > peak) peak = amp
            i += 2
        }
        return peak
    }

    /**
     * Second-order high-pass (about 170 Hz) over 16-bit little-endian PCM.
     *
     * This keeps speech, traffic and room sounds, and removes the mains hum
     * and handling rumble that dominate a quiet-room recording. Coefficients
     * follow the standard RBJ audio-EQ cookbook with Q = 0.707. The caller
     * applies it twice (4th order): mains hum sits at 50/60 Hz and its first
     * harmonics, which a single stage only partly removes.
     */
    private fun highPass(pcm: ByteArray, sampleRate: Int): ByteArray {
        val w0 = 2.0 * Math.PI * 170.0 / sampleRate
        val cosW = Math.cos(w0)
        val alpha = Math.sin(w0) / (2.0 * 0.7071)
        val a0 = 1.0 + alpha
        val b0 = ((1.0 + cosW) / 2.0) / a0
        val b1 = (-(1.0 + cosW)) / a0
        val b2 = b0
        val a1 = (-2.0 * cosW) / a0
        val a2 = (1.0 - alpha) / a0
        val out = ByteArray(pcm.size)
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0
        var i = 0
        while (i + 1 < pcm.size) {
            val x = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xff))
                .toShort().toInt().toDouble()
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            val s = Math.round(y).toInt().coerceIn(-32768, 32767)
            out[i] = (s and 0xff).toByte()
            out[i + 1] = ((s shr 8) and 0xff).toByte()
            x2 = x1; x1 = x
            y2 = y1; y1 = y
            i += 2
        }
        return out
    }

    /** Gain that lifts [peak] to ~70% of full scale. 1× when already loud, max 8×. */
    private fun normalizationGain(peak: Int): Float {
        if (peak <= 0) return 1f
        return (0.7f * Short.MAX_VALUE / peak).coerceIn(1f, 8f)
    }

    /** Multiply 16-bit little-endian PCM by [gain], clipping to the 16-bit range. */
    private fun applyGain(pcm: ByteArray, gain: Float): ByteArray {
        if (gain <= 1f) return pcm
        val out = ByteArray(pcm.size)
        var i = 0
        while (i + 1 < pcm.size) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xff)).toShort().toInt()
            val scaled = (sample * gain).toInt().coerceIn(-32768, 32767)
            out[i] = (scaled and 0xff).toByte()
            out[i + 1] = ((scaled shr 8) and 0xff).toByte()
            i += 2
        }
        return out
    }

    /** Write mono 16-bit PCM as a plain RIFF/WAVE file (no encoder needed). */
    private fun writeWav(file: File, pcm: ByteArray, sampleRate: Int) {
        val dataSize = pcm.size
        val header = ByteArray(44)
        fun ascii(offset: Int, s: String) {
            for (k in s.indices) header[offset + k] = s[k].code.toByte()
        }
        fun intLe(offset: Int, v: Int) {
            header[offset] = (v and 0xff).toByte()
            header[offset + 1] = ((v shr 8) and 0xff).toByte()
            header[offset + 2] = ((v shr 16) and 0xff).toByte()
            header[offset + 3] = ((v shr 24) and 0xff).toByte()
        }
        fun shortLe(offset: Int, v: Int) {
            header[offset] = (v and 0xff).toByte()
            header[offset + 1] = ((v shr 8) and 0xff).toByte()
        }
        ascii(0, "RIFF")
        intLe(4, 36 + dataSize)
        ascii(8, "WAVE")
        ascii(12, "fmt ")
        intLe(16, 16)
        shortLe(20, 1)                  // PCM
        shortLe(22, 1)                  // mono
        intLe(24, sampleRate)
        intLe(28, sampleRate * 2)       // byte rate
        shortLe(32, 2)                  // block align
        shortLe(34, 16)                 // bits per sample
        ascii(36, "data")
        intLe(40, dataSize)
        file.outputStream().use { out ->
            out.write(header)
            out.write(pcm)
        }
    }

    /**
     * Post an actionable notification when a capture fails, so a "failed"
     * command explains itself instead of the user guessing. The most common
     * non-obvious cause is Camera/Microphone granted "Only while using the
     * app": the OS then blocks the camera and mutes the mic whenever the app
     * is backgrounded or the screen is locked. Best-effort — never crashes.
     */
    private fun notifyCaptureBlocked(command: String, e: Exception) {
        try {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val msg = when {
                e is android.hardware.camera2.CameraAccessException ||
                    (e.message ?: "").contains("CAMERA_DISABLED") ->
                    "Camera blocked by Android. Allow Camera for Magneetar " +
                    "(Settings → Magneetar → Permissions) to capture from a locked screen."
                command == "capture_audio" ->
                    "Microphone may be muted. Set Microphone to \"Allow all the time\" " +
                    "(Settings → Magneetar → Permissions) for background recording."
                else -> "Capture failed: ${e.message ?: "unknown error"}. Try again."
            }
            mgr.notify(
                NOTIF_ID + 5,
                NotificationCompat.Builder(this, CHANNEL_ID)
                    .setContentTitle("Magneetar capture failed")
                    .setContentText(msg)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(msg))
                    .setSmallIcon(R.drawable.ic_stat_magneetar)
                    .setContentIntent(openAppSettingsPendingIntent())
                    .setAutoCancel(true)
                    .build()
            )
        } catch (ex: Exception) { /* notifications are best-effort */ }
    }

    // ── Location helpers (best-effort, never fatal) ─────────────────────────

    // LOCATION permission is runtime-granted during onboarding (PermissionsActivity);
    // these calls are purely best-effort metadata and are wrapped in try/catch,
    // so a revoked permission degrades to null coordinates — never a crash.
    @android.annotation.SuppressLint("MissingPermission")
    private fun lastLat(): Double? {
        return try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
            lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)?.latitude
                ?: lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)?.latitude
        } catch (e: Exception) { null }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun lastLng(): Double? {
        return try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
            lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)?.longitude
                ?: lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)?.longitude
        } catch (e: Exception) { null }
    }

    // ── HTTP ────────────────────────────────────────────────────────────────

    private fun authHeaders(): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        if (accessToken != null) {
            headers["Authorization"] = "Bearer $accessToken"
        } else {
            val deviceKey = prefs().getString("device_key", "") ?: ""
            if (deviceKey.isNotEmpty()) headers["x-device-key"] = deviceKey
            else headers["x-api-key"] = DEVICE_KEY
        }
        return headers
    }

    private suspend fun uploadMedia(type: String, bytes: ByteArray, lat: Double?, lng: Double?) {
        Log.i(TAG, "Uploading $type media: ${bytes.size} bytes")
        val body = JSONObject().apply {
            put("device_id", prefs().getString("device_id", "") ?: "")
            put("type", type)
            put("data_b64", Base64.encodeToString(bytes, Base64.NO_WRAP))
            put("timestamp", isoNow())
            if (lat != null) put("lat", lat)
            if (lng != null) put("lng", lng)
        }.toString().toRequestBody(JSON)

        val ok = post("/api/device/media", body)
        if (!ok) {
            Log.e(TAG, "Media upload failed for $type")
            throw IllegalStateException("Media upload rejected by server")
        }
        Log.i(TAG, "$type media uploaded successfully")
    }

    private suspend fun ackCommand(id: Int, status: String, failureReason: String? = null) {
        // At-most-once memory: record the definitive outcome so a lost ack can
        // never turn into a re-execution — the TrackingService poll consults
        // the same tracker and re-acks instead of re-capturing (see
        // RecentCommandTracker).
        RecentCommandTracker.persistent(this).remember(id, status)
        val body = JSONObject().apply {
            put("status", status)
            if (failureReason != null) put("failure_reason", failureReason)
        }.toString().toRequestBody(JSON)
        post("/api/device/commands/$id/ack", body)
    }

    private suspend fun post(path: String, body: RequestBody): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val builder = Request.Builder().url("$SERVER$path").post(body)
                authHeaders().forEach { (k, v) -> builder.addHeader(k, v) }
                val response = client.newCall(builder.build()).execute()
                if (response.code in 200..299) {
                    response.close()
                    true
                } else if (response.code == 401) {
                    response.close()
                    if (refreshToken != null && refreshAccessToken()) {
                        val retry = Request.Builder().url("$SERVER$path").post(body)
                        authHeaders().forEach { (k, v) -> retry.addHeader(k, v) }
                        client.newCall(retry.build()).execute().use { r -> r.code in 200..299 }
                    } else {
                        false
                    }
                } else {
                    response.close()
                    false
                }
            } catch (e: Exception) { false }
        }

    private suspend fun refreshAccessToken(): Boolean {
        val rt = refreshToken ?: return false
        return try {
            val body = JSONObject().apply { put("refresh_token", rt) }.toString().toRequestBody(JSON)
            val builder = Request.Builder().url("$SERVER/api/device/refresh").post(body)
            client.newCall(builder.build()).execute().use { resp ->
                if (resp.code in 200..299 && resp.body != null) {
                    val json = JSONObject(resp.body!!.string())
                    accessToken = json.optString("token").takeIf { it.isNotEmpty() }
                    refreshToken = json.optString("refresh_token").takeIf { it.isNotEmpty() }
                    accessToken != null
                } else {
                    false
                }
            }
        } catch (e: Exception) { false }
    }

    private fun isoNow(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }
}
