package com.magneetar.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Lock screen for the signed-in app.
 *
 * Without this screen, anyone who picked up the phone while Magneetar was open
 * could read the owner's devices, locations and alerts — the app trusted the
 * phone's own lock screen instead of asking again. This screen asks for the
 * phone's fingerprint or PIN every time the app comes back to the front (after
 * the short grace in [SessionManager.BACKGROUND_GRACE_MS]) and after
 * [SessionManager.IDLE_TIMEOUT_MS] of no touch.
 *
 * Fallbacks, in order:
 *  1. Fingerprint / face / device PIN (the phone's own credential).
 *  2. A plain "Sign in with password" button that clears the tokens and opens
 *     the sign-in screen, for phones with no screen lock set.
 *
 * The screen sets FLAG_SECURE so the app's content never shows in the recents
 * thumbnail and cannot be captured by a screen recorder.
 */
class AppLockActivity : AppCompatActivity() {

    private lateinit var tvHint: TextView
    private lateinit var btnUnlock: Button
    private var prompt: BiometricPrompt? = null
    private var authenticated = false

    private val canUseDeviceCredential: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    private val allowedAuthenticators: Int
        get() = if (canUseDeviceCredential) {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // No screenshots, no recents preview of what is behind this screen.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false

        // Back must not skip the lock (and must not leave the app either).
        // The deprecated onBackPressed override is not always called on
        // Android 13+, so the dispatcher callback is the reliable path.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* stay locked */ }
        })

        setContentView(R.layout.activity_app_lock)
        tvHint = findViewById(R.id.tv_lock_hint)
        btnUnlock = findViewById(R.id.btn_lock_unlock)

        btnUnlock.setOnClickListener { startAuth() }
        findViewById<Button>(R.id.btn_lock_signin).setOnClickListener { signInAgain() }

        val canAuth = BiometricManager.from(this).canAuthenticate(allowedAuthenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            // No screen lock on this phone → the only safe way in is the password.
            tvHint.setText(R.string.lock_no_credential)
            btnUnlock.visibility = View.GONE
        } else {
            prompt = buildPrompt()
            startAuth()
        }
    }

    private fun buildPrompt(): BiometricPrompt = BiometricPrompt(
        this,
        ContextCompat.getMainExecutor(this),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlock()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // Cancelled or failed: keep the screen up and let the user retry.
                tvHint.text = errString
                btnUnlock.visibility = View.VISIBLE
            }

            override fun onAuthenticationFailed() {
                tvHint.setText(R.string.lock_try_again)
            }
        },
    )

    private fun startAuth() {
        if (authenticated) return
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.lock_title))
            .setSubtitle(getString(R.string.lock_subtitle))
        if (canUseDeviceCredential) {
            builder.setAllowedAuthenticators(allowedAuthenticators)
        } else {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            builder.setNegativeButtonText(getString(R.string.lock_signin))
        }
        try {
            prompt?.authenticate(builder.build())
        } catch (_: Exception) {
            tvHint.setText(R.string.lock_no_credential)
        }
    }

    private fun unlock() {
        authenticated = true
        // Clear the lock mark, otherwise the dashboard would open the lock
        // screen again straight away.
        SecurityManager.unlockApp(this)
        SessionManager.clearBackgroundAt(this)
        TokenVault.recordInteraction(this)
        TokenVault.markBioAuthenticated(this)
        finish()
    }

    /**
     * Full sign-out: clear the tokens and send the user to the password screen.
     * The email stays to pre-fill the field, so the owner does not retype it.
     */
    private fun signInAgain() {
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val email = prefs.getString("user_email", "") ?: ""

        TokenVault.clear(this)
        prefs.edit()
            .remove("server_url")
            .remove("user_name")
            .remove("auth_method")
            .remove("selected_device_id")
            .remove("session_last_interaction")
            .remove("session_start_time")
            .remove("session_bio_authenticated")
            .apply()
        SecurityManager.markLocked(this)
        SessionManager.recordBackgroundAt(this)

        startActivity(Intent(this, SignInActivity::class.java).apply {
            putExtra("email", email)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

}
