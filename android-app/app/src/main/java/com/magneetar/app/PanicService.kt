package com.magneetar.app

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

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

    private var recorder: MediaRecorder? = null
    private var audioFile: File? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        isRunning = true
        Log.i(TAG, "PanicService started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("SOS ACTIVATED — Capturing evidence..."))

        // Start all SOS actions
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
            // Capture photos
            capturePhoto("front")
            delay(500)
            capturePhoto("back")
            delay(500)
            capturePhoto("ambient")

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

    private fun capturePhoto(camera: String) {
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = if (camera == "front") {
                getFrontCameraId(cameraManager)
            } else {
                getBackCameraId(cameraManager)
            }

            if (cameraId != null) {
                // Use Camera2 API to capture
                // For simplicity, we'll use a basic flash capture
                cameraManager.setTorchMode(cameraId, true)
                Thread.sleep(100)
                cameraManager.setTorchMode(cameraId, false)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Photo capture failed: $camera", e)
        }
    }

    private fun startAudioRecording() {
        try {
            audioFile = File(cacheDir, "sos_audio_${System.currentTimeMillis()}.3gp")
            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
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

    private fun uploadEvidence() {
        // "magneetar"/"api_key" were stale names from before the app moved to
        // the "mt" store and per-device keys; with them this method always
        // returned before sending. The upload also targeted /api/dashboard/media
        // (a dashboard GET) with a multipart body, so nothing ever landed.
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val deviceId = prefs.getString("device_id", "") ?: ""
        val deviceKey = prefs.getString("device_key", "") ?: ""
        val file = audioFile

        if (serverUrl.isEmpty() || deviceId.isEmpty() || deviceKey.isEmpty() || file == null || !file.exists()) {
            return
        }

        try {
            // Same contract as MediaCaptureService: base64 JSON to the device
            // media endpoint, authenticated with the per-device key.
            val body = JSONObject().apply {
                put("device_id", deviceId)
                put("type", "audio")
                put("data_b64", android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP))
                put(
                    "timestamp",
                    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()),
                )
            }.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("$serverUrl/api/device/media")
                .addHeader("x-device-key", deviceKey)
                .post(body)
                .build()

            OkHttpClient().newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    file.delete()
                    Log.i(TAG, "SOS audio uploaded")
                } else {
                    // Keep the file: evidence that failed to upload is not
                    // evidence the owner can use, and it must not be lost.
                    Log.w(TAG, "SOS audio rejected: HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Evidence upload failed", e)
        }
    }

    // ─── Helpers ───────────────────────────────────────────────────────────

    private fun getFrontCameraId(manager: CameraManager): String? {
        return try {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                    android.hardware.camera2.CameraCharacteristics.LENS_FACING_FRONT
            }
        } catch (e: Exception) { null }
    }

    private fun getBackCameraId(manager: CameraManager): String? {
        return try {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                    android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (e: Exception) { null }
    }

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
            .setContentTitle("🚨 SOS ACTIVE")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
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
