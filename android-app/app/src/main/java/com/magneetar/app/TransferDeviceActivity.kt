package com.magneetar.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Move a phone to the signed-in account with an owner-issued transfer code.
 *
 * The phone is often still owned by an old account: after a reinstall under a
 * new account, or on a second-hand phone. The server refuses to link it (403
 * "Device already linked to another account"), so the app shows this screen.
 * The old owner creates the code in the dashboard; the person holding the
 * phone enters it here. The request carries the device key, so a leaked code
 * alone cannot move the phone.
 */
class TransferDeviceActivity : AppCompatActivity() {

    private lateinit var etCode: EditText
    private lateinit var btnTransfer: Button
    private lateinit var btnRequestRelease: Button
    private lateinit var tvStatus: TextView

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var polling = false

    private val pollForAnswer = object : Runnable {
        override fun run() {
            if (!polling) return
            checkReleaseStatus()
            handler.postDelayed(this, 15_000L)
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val JSON = "application/json".toMediaType()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_transfer_device)

        etCode = findViewById(R.id.et_transfer_code)
        btnTransfer = findViewById(R.id.btn_transfer)
        tvStatus = findViewById(R.id.tv_transfer_status)

        btnRequestRelease = findViewById(R.id.btn_request_release)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        btnTransfer.setOnClickListener { submit() }
        btnRequestRelease.setOnClickListener { requestRelease() }
    }

    override fun onDestroy() {
        polling = false
        handler.removeCallbacks(pollForAnswer)
        super.onDestroy()
    }

    /**
     * Ask the owner to release this phone instead of typing a code.
     *
     * The server emails the owner a one-tap Approve link and releases the
     * phone by itself after 72 hours if nobody answers. This screen then
     * polls the status so the phone adopts the new account without the user
     * doing anything else.
     */
    private fun requestRelease() {
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val deviceId = prefs.getString("device_id", "") ?: ""
        val deviceKey = prefs.getString("device_key", "") ?: ""
        val userToken = TokenVault.accessToken(this)

        if (serverUrl.isEmpty() || userToken.isEmpty()) {
            showStatus(getString(R.string.signin_subtitle))
            return
        }
        if (deviceId.isEmpty() || deviceKey.isEmpty()) {
            showStatus(getString(R.string.transfer_device_not_ready))
            return
        }

        btnRequestRelease.isEnabled = false
        showStatus(getString(R.string.release_sending))

        val body = JSONObject().put("device_id", deviceId).toString()
        val request = Request.Builder()
            .url("$serverUrl/api/device/release-request")
            .addHeader("Authorization", "Bearer $userToken")
            .addHeader("x-device-key", deviceKey)
            .post(body.toRequestBody(JSON))
            .build()

        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                runOnUiThread {
                    btnRequestRelease.isEnabled = true
                    showStatus(getString(R.string.release_error))
                }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val text = response.body?.string() ?: ""
                runOnUiThread {
                    if (!response.isSuccessful) {
                        btnRequestRelease.isEnabled = true
                        val detail = try {
                            JSONObject(text).optString("detail")
                        } catch (_: Exception) {
                            ""
                        }
                        showStatus(detail.ifEmpty { getString(R.string.release_error) })
                        return@runOnUiThread
                    }

                    val json = try {
                        JSONObject(text)
                    } catch (_: Exception) {
                        JSONObject()
                    }
                    when (json.optString("status")) {
                        "unowned" -> {
                            btnRequestRelease.isEnabled = true
                            showStatus(getString(R.string.release_unowned))
                        }
                        "pending" -> {
                            val masked = json.optString("owner_email")
                            showStatus(
                                if (masked.isNotEmpty() && masked != "•••") {
                                    getString(R.string.release_waiting, masked)
                                } else {
                                    getString(R.string.release_no_email)
                                }
                            )
                            startPolling()
                        }
                        else -> {
                            btnRequestRelease.isEnabled = true
                            startPolling()
                        }
                    }
                }
            }
        })
    }

    private fun startPolling() {
        if (polling) return
        polling = true
        handler.postDelayed(pollForAnswer, 5_000L)
    }

    private fun checkReleaseStatus() {
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val deviceId = prefs.getString("device_id", "") ?: ""
        val deviceKey = prefs.getString("device_key", "") ?: ""
        if (serverUrl.isEmpty() || deviceId.isEmpty()) return

        val request = Request.Builder()
            .url("$serverUrl/api/device/release-status?device_id=$deviceId")
            .addHeader("x-device-key", deviceKey)
            .get()
            .build()

        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                // Offline: keep polling, the answer stays valid for 72 hours.
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val text = response.body?.string() ?: ""
                if (!response.isSuccessful) return
                val status = try {
                    JSONObject(text).optString("status")
                } catch (_: Exception) {
                    return
                }
                runOnUiThread {
                    when (status) {
                        "released_owner", "released_auto" -> finishRelease()
                        "denied" -> {
                            polling = false
                            handler.removeCallbacks(pollForAnswer)
                            btnRequestRelease.isEnabled = true
                            showStatus(getString(R.string.release_denied))
                        }
                    }
                }
            }
        })
    }

    private fun finishRelease() {
        polling = false
        handler.removeCallbacks(pollForAnswer)
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        prefs.edit().putBoolean("device_linked_elsewhere", false).apply()
        ContextCompat.startForegroundService(
            this@TransferDeviceActivity,
            Intent(this@TransferDeviceActivity, TrackingService::class.java)
        )
        tvStatus.setTextColor(ContextCompat.getColor(this@TransferDeviceActivity, R.color.status_online))
        tvStatus.text = getString(R.string.transfer_success)
        tvStatus.visibility = View.VISIBLE
        // The owner just confirmed the transfer here — no second prompt.
        SecurityManager.unlockApp(this)
        handler.postDelayed({
            startActivity(
                Intent(this@TransferDeviceActivity, DashboardActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
            finish()
        }, 1200)
    }

    private fun submit() {
        val prefs = getSharedPreferences("mt", MODE_PRIVATE)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val deviceId = prefs.getString("device_id", "") ?: ""
        val deviceKey = prefs.getString("device_key", "") ?: ""
        val userToken = TokenVault.accessToken(this)
        val code = etCode.text.toString().trim().uppercase()

        if (serverUrl.isEmpty() || userToken.isEmpty()) {
            showStatus("Sign in first, then try again.")
            return
        }
        if (deviceId.isEmpty() || deviceKey.isEmpty()) {
            showStatus("This phone is not registered yet. Keep the app open for a moment and try again.")
            return
        }
        if (code.length < 4) {
            showStatus("Enter the full transfer code.")
            return
        }

        btnTransfer.isEnabled = false
        showStatus("Checking the code…")

        val body = JSONObject().put("device_id", deviceId).put("code", code).toString()
        val request = Request.Builder()
            .url("$serverUrl/api/device/transfer")
            .addHeader("Authorization", "Bearer $userToken")
            .addHeader("x-device-key", deviceKey)
            .post(body.toRequestBody(JSON))
            .build()

        client.newCall(request).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                runOnUiThread {
                    btnTransfer.isEnabled = true
                    showStatus("No connection. Check your network and try again.")
                }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val text = response.body?.string() ?: ""
                runOnUiThread {
                    btnTransfer.isEnabled = true
                    if (response.isSuccessful) {
                        prefs.edit().putBoolean("device_linked_elsewhere", false).apply()
                        // Re-register so the phone adopts its new owner at once.
                        ContextCompat.startForegroundService(
                            this@TransferDeviceActivity,
                            Intent(this@TransferDeviceActivity, TrackingService::class.java)
                        )
                        tvStatus.setTextColor(ContextCompat.getColor(this@TransferDeviceActivity, R.color.status_online))
                        tvStatus.text = getString(R.string.transfer_success)
                        tvStatus.visibility = View.VISIBLE
                        etCode.postDelayed({
                            startActivity(
                                Intent(this@TransferDeviceActivity, DashboardActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                }
                            )
                            finish()
                        }, 1200)
                    } else {
                        val detail = try {
                            JSONObject(text).optString("detail")
                        } catch (_: Exception) {
                            ""
                        }
                        showStatus(detail.ifEmpty { getString(R.string.transfer_failed) })
                    }
                }
            }
        })
    }

    private fun showStatus(message: String) {
        tvStatus.setTextColor(ContextCompat.getColor(this, R.color.status_offline))
        tvStatus.text = message
        tvStatus.visibility = View.VISIBLE
    }
}
