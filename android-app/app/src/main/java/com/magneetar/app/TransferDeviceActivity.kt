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
    private lateinit var tvStatus: TextView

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

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        btnTransfer.setOnClickListener { submit() }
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
