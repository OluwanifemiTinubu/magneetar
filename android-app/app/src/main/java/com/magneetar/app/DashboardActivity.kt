package com.magneetar.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import okhttp3.*
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class DashboardActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView

    // Touch activity, so a screen that is open but untouched still locks after
    // the idle timeout. Writing prefs on every touch would be wasteful, so a
    // write happens at most once every 5 seconds.
    private var lastTouchAt: Long = 0L
    private var lockScreenVisible = false

    // Session timer — uses TokenVault's banking-standard timeouts:
    //   - 15 min idle → lock overlay (re-auth required)
    //   - 24h hard timeout → force sign-in
    private val sessionHandler = Handler(Looper.getMainLooper())
    private val sessionCheckRunnable = object : Runnable {
        override fun run() {
            checkSession()
            sessionHandler.postDelayed(this, 30_000L) // Check every 30s
        }
    }

    // Screen receiver
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> { /* Timer keeps running */ }
                Intent.ACTION_SCREEN_ON -> TokenVault.recordInteraction(this@DashboardActivity)
                Intent.ACTION_USER_PRESENT -> TokenVault.recordInteraction(this@DashboardActivity)
            }
        }
    }

    /**
     * Start both capture watches from this (foreground) screen.
     *
     * This is the real re-arm path: a "Re-arm" notification opens the app
     * (see CaptureRearm), the app is visible, so the camera|microphone
     * foreground services may start. Silent when the build has capture off,
     * or when a grant is missing — the service posts its own "fix the
     * permission" notice then.
     */
    private fun armRemoteCapture() {
        if (!FeatureFlags.SILENT_CAPTURE_ENABLED) return
        if (PermissionHelper.hasCamera(this) && PermissionHelper.hasMic(this)
            && !MediaCaptureService.isArmed
        ) {
            try {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, MediaCaptureService::class.java)
                        .setAction(MediaCaptureService.ACTION_ARM),
                )
            } catch (_: Exception) {
                // Never block the dashboard on a capture service start.
            }
        }
        // The audio watch was only ever armed from the notification, so a
        // phone that never tapped it had no audio evidence at all.
        if (PermissionHelper.hasMic(this) && !ArmedAudioService.isArmed) {
            try {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, ArmedAudioService::class.java)
                        .setAction(ArmedAudioService.ACTION_ARM),
                )
            } catch (_: Exception) {
                // Same rule: the dashboard keeps working without it.
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Bank-app rule: the device list, map and alerts are never in the
        // recents thumbnail and never in a screen recording.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)

        // Runtime grants do not survive a reinstall or "clear data", and a
        // revoked LOCATION permission only shows up as silent tracker errors.
        // Send the user to the permission screen once, so the phone asks
        // instead of pretending to track. Skip the redirect when the user
        // already chose "Continue Anyway" — otherwise it loops.
        val skippedPermissions =
            getSharedPreferences("mt", MODE_PRIVATE)
                .getBoolean("permission_skip_acknowledged", false)
        if (!skippedPermissions &&
            (!PermissionHelper.hasLocation(this) || !PermissionHelper.hasNotifications(this))
        ) {
            startActivity(Intent(this, PermissionsActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }

        setContentView(R.layout.activity_dashboard_v2)

        // Arm remote capture while the app is visible. Android 14+ refuses to
        // start a camera|microphone service from the background, so this open
        // screen is the only legal moment; once armed, a remote photo or
        // audio command runs with no user action. The armed service shows a
        // notification, so this is never hidden from the phone's user.
        armRemoteCapture()

        // Edge-to-edge: keep the tabs clear of the status bar, otherwise the
        // page title draws on top of the clock.
        val container = findViewById<android.view.View>(R.id.fragment_container)
        ViewCompat.setOnApplyWindowInsetsListener(container) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(v.paddingLeft, bars.top, v.paddingRight, 0)
            insets
        }

        bottomNav = findViewById(R.id.bottom_nav)
        // The tab bar owns the bottom inset: tab names stay above the
        // gesture bar instead of being drawn under it.
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, bars.bottom)
            insets
        }

        // Start locked. Nothing sensitive is drawn until the fingerprint/PIN
        // check in onStart passes.
        if (SecurityManager.isLocked(this)) hideSensitiveContent()

        // Fragment references
        val homeFragment = HomeFragment()
        val mapFragment = MapFragment()
        val devicesFragment = DevicesFragment()
        val alertsFragment = AlertsFragment()
        val securityFragment = SecurityFragment()

        // Default: Home
        loadFragment(homeFragment, "home")

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> { loadFragment(homeFragment, "home"); true }
                R.id.nav_map -> { loadFragment(mapFragment, "map"); true }
                R.id.nav_devices -> { loadFragment(devicesFragment, "devices"); true }
                R.id.nav_alerts -> { loadFragment(alertsFragment, "alerts"); true }
                R.id.nav_security -> { loadFragment(securityFragment, "security"); true }
                else -> false
            }
        }

        // Register screen receiver
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, filter)

        // Start services
        startServicesSafe()

        // Load device ID for commands
        loadDeviceId()

        // Start session tracking
        TokenVault.recordInteraction(this)
        sessionHandler.postDelayed(sessionCheckRunnable, 30_000L)
    }

    override fun onStart() {
        super.onStart()
        lockScreenVisible = false
        // Every entry — cold start, back from the home screen, another app or
        // screen-off — asks for the phone's fingerprint/PIN again (see
        // AppLockActivity). Skipped when a redirect is in flight (isFinishing)
        // or during a rotation.
        if (!isFinishing && !isChangingConfigurations && SecurityManager.shouldLockOnResume(this)) {
            hideSensitiveContent()
            showLockScreen()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!SecurityManager.isLocked(this)) showSensitiveContent()
        // Back from a re-arm notification, from the permission screen or from
        // any other app: the dashboard is visible now, so arm again.
        armRemoteCapture()
        TokenVault.recordInteraction(this)
        checkSession()
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // Leaving the app locks it: the next look needs the fingerprint/PIN
        // again. A finishing activity (sign-out, permission redirect) is not
        // a background trip, so it is skipped.
        if (!isFinishing && !isChangingConfigurations) {
            SecurityManager.markLocked(this)
            SessionManager.recordBackgroundAt(this)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            val now = System.currentTimeMillis()
            if (now - lastTouchAt > 5_000L) {
                lastTouchAt = now
                TokenVault.recordInteraction(this)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onDestroy() {
        super.onDestroy()
        sessionHandler.removeCallbacks(sessionCheckRunnable)
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
    }

    private fun loadFragment(fragment: Fragment, tag: String) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment, tag)
            .commit()
    }

    fun navigateToTab(itemId: Int) {
        bottomNav.selectedItemId = itemId
    }

    private fun loadDeviceId() {
        val prefs = getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(this)

        if (serverUrl.isEmpty() || userToken.isEmpty()) return

        val request = Request.Builder()
            .url("$serverUrl/api/dashboard/devices")
            .addHeader("Authorization", "Bearer $userToken")
            .get()
            .build()

        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .build()
            .newCall(request).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {}
                override fun onResponse(call: Call, response: Response) {
                    val body = response.body?.string() ?: return
                    try {
                        val json = JSONObject(body)
                        val arr = json.optJSONArray("devices") ?: return
                        if (arr.length() > 0) {
                            val deviceId = arr.getJSONObject(0).optString("device_id", "")
                            prefs.edit().putString("selected_device_id", deviceId).apply()
                        }
                    } catch (_: Exception) {}
                }
            })
    }

    // ── Session Management (Opay-style) ──

    private fun checkSession() {
        when {
            // Hard timeout: 24h → force re-login
            TokenVault.isHardTimeout(this) -> {
                forceSignOut("Session expired. Please sign in again.")
            }
            // Token missing → force re-login
            TokenVault.accessToken(this).isEmpty() -> {
                forceSignOut("Session expired.")
            }
            // Idle timeout: the screen stayed open with no touch for 15 min.
            // An unattended open app must not stay readable.
            TokenVault.isSessionExpired(this) -> showLockScreen()
        }
    }

    /**
     * Ask for fingerprint/PIN before the dashboard is readable again.
     * [lockScreenVisible] stops the 30s timer from stacking lock screens.
     */
    private fun showLockScreen() {
        if (lockScreenVisible) return
        lockScreenVisible = true
        SecurityManager.markLocked(this)
        startActivity(Intent(this, AppLockActivity::class.java))
    }

    /** Hide the dashboard content while the lock screen is up. */
    private fun hideSensitiveContent() = setSensitiveContentVisible(false)

    private fun showSensitiveContent() = setSensitiveContentVisible(true)

    private fun setSensitiveContentVisible(visible: Boolean) {
        // The whole content view, not just the fragments: a header or a tab
        // could otherwise show for a frame before the lock screen appears.
        val state = if (visible) android.view.View.VISIBLE else android.view.View.INVISIBLE
        findViewById<android.view.View>(android.R.id.content)?.visibility = state
    }

    private fun forceSignOut(message: String) {
        TokenVault.clear(this)
        // Only clear session data, NOT onboarding_complete
        getSharedPreferences("mt", MODE_PRIVATE).edit()
            .remove("server_url")
            .remove("user_email")
            .remove("user_name")
            .remove("auth_method")
            .remove("selected_device_id")
            .remove("last_interaction")
            .remove("last_background_time")
            .remove("session_last_interaction")
            .remove("session_start_time")
            .remove("session_bio_authenticated")
            .apply()
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

    // ── Services ──

    private fun startServicesSafe() {
        try {
            ContextCompat.startForegroundService(this, Intent(this, TrackingService::class.java))
            ContextCompat.startForegroundService(this, Intent(this, PersistenceService::class.java))
            try { WatchdogReceiver.scheduleWatchdog(this) } catch (_: Exception) {}
            try { HealthCheckWorker.schedule(this) } catch (_: Exception) {}
        } catch (e: Exception) {
            android.util.Log.e("DashboardActivity", "Services failed: ${e.message}")
        }
    }
}
