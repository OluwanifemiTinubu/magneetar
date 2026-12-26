package com.magneetar.app

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.*
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.media.ImageReader
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * PanicService — one-tap SOS system.
 *
 * When activated:
 * 1. Starts capturing evidence (photos + audio)
 * 2. Shares real-time GPS location (3s updates)
 * 3. Sends SOS alert to family circle
 * 4. Can trigger siren (vibration + flash)
 * 5. Shows "SOS ACTIVE" on lock screen
 */
class PanicService : Service() {

    companion object {
        private const val TAG = "PanicService"
        private const val NOTIFICATION_ID = 9999
        private const val CHANNEL_ID = "panic_sos"

        private var isRunning = false
        fun isActive() = isRunning

        fun start(context: Context) {
            val intent = Intent(context, PanicService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PanicService::class.java))
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var locationJob: Job? = null
    private var evidenceJob: Job? = null
    private var sirenJob: Job? = null
    private var sosJob: Job? = null

    private var recorder: MediaRecorder? = null
    private var audioFile: File? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        isRunning = true
        Log.i(TAG, "PanicService started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat("SOS ACTIVATED — Capturing evidence...")

        // Start all SOS actions. The alert goes first: panicking is a
        // time-critical act and the family must hear about it even if the
        // camera is blocked or the mic is muted.
        sosJob = scope.launch { reportSos() }
        evidenceJob = scope.launch { captureEvidence() }
        locationJob = scope.launch { shareLocationRealtime() }
        sirenJob = scope.launch { activateSiren() }

        // Auto-stop after 10 minutes
        scope.launch {
            delay(10 * 60 * 1000)
            stopSelf()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        scope.cancel()
        stopRecording()
        Log.i(TAG, "PanicService stopped")
        super.onDestroy()
    }

    // ─── Evidence Capture ──────────────────────────────────────────────────

    private suspend fun captureEvidence() {
        try {
            // Real stills, not a torch flash: an SOS that only blinked the
            // light produced no evidence at all.
            captureAndUploadPhoto("front")
            delay(500)
            captureAndUploadPhoto("back")

            // Start audio recording
            startAudioRecording()
            delay(10000) // Record 10 seconds
            stopRecording()

            // Upload evidence
            uploadEvidence()

            // Update notification
            updateNotification("Evidence captured and uploaded")
        } catch (e: Exception) {
            Log.e(TAG, "Evidence capture failed", e)
        }
    }

    private suspend fun captureAndUploadPhoto(lens: String) {
        try {
            val facing = if (lens == "front") {
                CameraCharacteristics.LENS_FACING_FRONT
            } else {
                CameraCharacteristics.LENS_FACING_BACK
            }
            val bytes = captureFromLens(facing)
            uploadMedia("photo", bytes)
            Log.i(TAG, "SOS $lens photo uploaded (${bytes.size} bytes)")
        } catch (e: Exception) {
            // One failing lens must not abort the other, the audio clip, or
            // the alert — the SOS is already in flight.
            Log.e(TAG, "Photo capture failed: $lens", e)
        }
    }

    /**
     * Camera2 still capture: open the lens, configure a JPEG ImageReader,
     * capture one frame and return its bytes. Same shape as
     * MediaCaptureService.captureFromLens, which is the path proven on
     * device; this one returns bytes instead of uploading so SOS can decide
     * what to do with them.
     */
    @SuppressLint("MissingPermission")
    private suspend fun captureFromLens(facing: Int): ByteArray {
        var camera: CameraDevice? = null
        var reader: ImageReader? = null
        var cameraThread: HandlerThread? = null
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraIdForLens(cameraManager, facing)
                ?: cameraManager.cameraIdList.firstOrNull()
                ?: throw IllegalStateException("No camera available on this device")

            cameraThread = HandlerThread("SosCameraThread").also { it.start() }
            val handler = Handler(cameraThread.looper)
            reader = ImageReader.newInstance(1280, 720, android.graphics.ImageFormat.JPEG, 2)
            val deferred = CompletableDeferred<ByteArray>()

            reader.setOnImageAvailableListener({ r ->
                val image = r.acquireLatestImage()
                if (image != null) {
                    try {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        deferred.complete(bytes)
                    } finally {
                        image.close()
                    }
                } else {
                    deferred.completeExceptionally(Exception("No image captured"))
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
                                    val request = opened.createCaptureRequest(
                                        CameraDevice.TEMPLATE_STILL_CAPTURE
                                    ).apply { addTarget(reader!!.surface) }
                                    session.capture(request.build(), null, handler)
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

            return withTimeout(20_000) { deferred.await() }
        } finally {
            try { reader?.close() } catch (_: Exception) {}
            try { camera?.close() } catch (_: Exception) {}
            try { cameraThread?.quitSafely() } catch (_: Exception) {}
        }
    }

    private fun cameraIdForLens(manager: CameraManager, facing: Int): String? {
        return try {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == facing
            }
        } catch (e: Exception) { null }
    }

    private fun startAudioRecording() {
        try {
            audioFile = File(cacheDir, "sos_audio_${System.currentTimeMillis()}.m4a")
            recorder = MediaRecorder().apply {
                // AAC at 44.1 kHz keeps the room audible. AMR-NB (8 kHz) is a
                // telephone band that turned every environment sound into
                // muffled noise — a thief's footsteps or a car door was lost.
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100)
                setAudioEncodingBitRate(96_000)
                setAudioChannels(1)
                setOutputFile(audioFile?.absolutePath)
                prepare()
                start()
            }
            Log.i(TAG, "Audio recording started")
        } catch (e: Exception) {
            Log.e(TAG, "Audio recording failed", e)
        }
    }

    private fun stopRecording() {
        try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
        } catch (e: Exception) {
            Log.e(TAG, "Stop recording failed", e)
        }
    }

    // ─── Location Sharing ──────────────────────────────────────────────────

    @SuppressLint("MissingPermission")
    private suspend fun shareLocationRealtime() {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val deviceId = prefs.getString("device_id", "") ?: ""
        val deviceKey = prefs.getString("device_key", "") ?: ""

        if (serverUrl.isEmpty() || deviceId.isEmpty() || deviceKey.isEmpty()) return

        while (scope.isActive) {
            try {
                val location = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

                if (location != null) {
                    sendLocationToServer(
                        serverUrl,
                        deviceId,
                        deviceKey,
                        location.latitude,
                        location.longitude,
                        location.accuracy.toDouble(),
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Location sharing failed", e)
            }
            delay(3000) // 3-second updates during SOS
        }
    }

    /**
     * SOS location pings go through the NORMAL device telemetry endpoint, not
     * a dashboard route: this service runs in the background with only the
     * device key, and the location must land in the device's real history (and
     * trigger Waari/geofence logic) exactly like a regular fix.
     */
    private fun sendLocationToServer(
        serverUrl: String,
        deviceId: String,
        deviceKey: String,
        lat: Double,
        lng: Double,
        accuracy: Double,
    ) {
        try {
            val json = JSONObject().apply {
                put("device_id", deviceId)
                put("lat", lat)
                put("lng", lng)
                put("accuracy_horizontal", accuracy)
                put("provider", "GPS")
                put(
                    "device_timestamp",
                    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date())
                )
            }

            val body = json.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url("$serverUrl/api/device/location")
                .addHeader("x-device-key", deviceKey)
                .post(body)
                .build()

            OkHttpClient().newCall(request).execute().close()
        } catch (e: Exception) {
            Log.e(TAG, "Send location failed", e)
        }
    }

    // ─── Siren ─────────────────────────────────────────────────────────────

    private suspend fun activateSiren() {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        val pattern = longArrayOf(0, 500, 200, 500, 200, 500)

        while (scope.isActive) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, 0)
                }
                delay(2000)
            } catch (e: Exception) {
                Log.e(TAG, "Siren failed", e)
            }
        }
    }

    // ─── Upload Evidence ───────────────────────────────────────────────────

    /**
     * Tell the family, not just the phone.
     *
     * Device-authenticated like the duress beacon (not the user session): an
     * SOS has to work with the screen locked and after the account tokens were
     * cleared. `kind=sos` keeps the alert honest — the recipient sees "panic
     * button pressed", not "duress PIN entered", and it is always delivered
     * (never silenced by quiet hours or per-device type toggles).
     */
    private fun reportSos() {
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val deviceId = prefs.getString("device_id", "") ?: ""
        val deviceKey = prefs.getString("device_key", "") ?: ""
        if (serverUrl.isEmpty() || deviceId.isEmpty() || deviceKey.isEmpty()) {
            Log.w(TAG, "Cannot report SOS — no server or device key")
            return
        }

        val lat = prefs.getFloat("last_lat", 0f).toDouble()
        val lng = prefs.getFloat("last_lng", 0f).toDouble()
        val battery = prefs.getInt("battery_percent", -1)

        try {
            val body = JSONObject().apply {
                put("device_id", deviceId)
                put("kind", "sos")
                // 0,0 means "never had a fix" here, not the Gulf of Guinea.
                if (lat != 0.0 && lng != 0.0) {
                    put("lat", lat)
                    put("lng", lng)
                }
                if (battery in 0..100) put("battery_percent", battery)
            }.toString().toRequestBody("application/json".toMediaType())

            client.newCall(
                Request.Builder()
                    .url("$serverUrl/api/device/duress")
                    .addHeader("x-device-key", deviceKey)
                    .post(body)
                    .build()
            ).execute().use { response ->
                if (response.isSuccessful) Log.i(TAG, "SOS alert sent to family circle")
                else Log.w(TAG, "SOS alert rejected: HTTP ${response.code}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "SOS alert failed", e)
        }
    }

    private fun uploadEvidence() {
        val file = audioFile
        if (file == null || !file.exists()) return

        if (uploadMedia("audio", file.readBytes())) {
            file.delete()
            Log.i(TAG, "SOS audio uploaded")
        } else {
            // Keep the file: evidence that failed to upload is not evidence
            // the owner can use, and it must not be lost.
            Log.w(TAG, "SOS audio upload failed — keeping ${file.absolutePath}")
        }
    }

    /**
     * POST base64 media to /api/device/media with the per-device key — the
     * same contract MediaCaptureService uses. "magneetar"/"api_key" were
     * stale prefs from before the app moved to the "mt" store, and the old
     * multipart body went to a dashboard GET, so nothing ever landed.
     */
    private fun uploadMedia(type: String, bytes: ByteArray): Boolean {
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val deviceId = prefs.getString("device_id", "") ?: ""
        val deviceKey = prefs.getString("device_key", "") ?: ""
        if (serverUrl.isEmpty() || deviceId.isEmpty() || deviceKey.isEmpty()) return false

        return try {
            val body = JSONObject().apply {
                put("device_id", deviceId)
                put("type", type)
                put("data_b64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                put(
                    "timestamp",
                    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()),
                )
            }.toString().toRequestBody("application/json".toMediaType())

            client.newCall(
                Request.Builder()
                    .url("$serverUrl/api/device/media")
                    .addHeader("x-device-key", deviceKey)
                    .post(body)
                    .build()
            ).execute().use { response ->
                if (response.isSuccessful) {
                    true
                } else {
                    Log.w(TAG, "$type media rejected: HTTP ${response.code}")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "$type upload failed", e)
            false
        }
    }

    /**
     * Start foreground WITH the camera|microphone|location type flags. On API
     * 34+ a service that touches those sensors while backgrounded must declare
     * the types here or the OS kills it; older APIs fall back to plain
     * startForeground. If the sensor types are refused (permission granted
     * "only while using the app"), the alert and location still go out — a SOS
     * without photos is better than no SOS.
     */
    @SuppressLint("ForegroundServiceType")
    private fun startForegroundCompat(text: String) {
        val notif = buildNotification(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
                return
            } catch (e: Exception) {
                Log.w(TAG, "Sensor foreground types refused: ${e.message}")
            }
        }
        startForeground(NOTIFICATION_ID, notif)
    }

    // ─── Helpers ───────────────────────────────────────────────────────────

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SOS Emergency",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Emergency SOS notification"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SOS ACTIVE")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_magneetar)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(text))
    }
}
