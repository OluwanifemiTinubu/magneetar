package com.magneetar.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class HomeFragment : Fragment() {

    private lateinit var tvSystemStatus: TextView
    private lateinit var tvScoreValue: TextView
    private lateinit var tvScoreLabel: TextView
    private lateinit var tvScoreIssues: TextView
    private lateinit var tvScoreAlert: TextView
    private lateinit var tvScoreTracking: TextView
    private lateinit var tvScoreImei: TextView
    private lateinit var dotSystemStatus: View
    private lateinit var progressScore: ScoreRingView
    private lateinit var tvDeviceCount: TextView
    private lateinit var tvDeviceName: TextView
    private lateinit var tvDeviceModel: TextView
    private lateinit var tvDeviceStatusBadge: TextView
    private lateinit var tvBattery: TextView
    private lateinit var tvLocation: TextView
    private lateinit var tvEmptyActivity: TextView
    private lateinit var tvViewAll: TextView
    private lateinit var tvTransferDevice: TextView

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val refreshHandler = Handler(Looper.getMainLooper())
    private val REFRESH_INTERVAL = 10_000L
    private val refreshRunnable = object : Runnable {
        override fun run() {
            loadDevices()
            loadActivity()
            refreshHandler.postDelayed(this, REFRESH_INTERVAL)
        }
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvSystemStatus = view.findViewById(R.id.tv_system_status)
        tvScoreValue = view.findViewById(R.id.tv_score_value)
        tvScoreLabel = view.findViewById(R.id.tv_score_label)
        tvScoreIssues = view.findViewById(R.id.tv_score_issues)
        tvScoreAlert = view.findViewById(R.id.tv_score_alert)
        tvScoreTracking = view.findViewById(R.id.tv_score_tracking)
        tvScoreImei = view.findViewById(R.id.tv_score_imei)
        dotSystemStatus = view.findViewById(R.id.dot_system_status)
        progressScore = view.findViewById(R.id.progress_score)
        tvDeviceCount = view.findViewById(R.id.tv_device_count)
        tvDeviceName = view.findViewById(R.id.tv_device_name)
        tvDeviceModel = view.findViewById(R.id.tv_device_model)
        tvDeviceStatusBadge = view.findViewById(R.id.tv_device_status_badge)
        tvBattery = view.findViewById(R.id.tv_battery)
        tvLocation = view.findViewById(R.id.tv_location)
        tvEmptyActivity = view.findViewById(R.id.tv_empty_activity)
        tvViewAll = view.findViewById(R.id.tv_view_all_alerts)
        tvTransferDevice = view.findViewById(R.id.tv_transfer_device)

        // The server refused to link this phone to the signed-in account
        // (another account owns it). The transfer code screen is the fix.
        tvTransferDevice.setOnClickListener {
            startActivity(Intent(requireContext(), TransferDeviceActivity::class.java))
        }

        // Quick actions
        view.findViewById<View>(R.id.cmd_lock)?.setOnClickListener { sendCommand("lock") }
        view.findViewById<View>(R.id.cmd_alarm)?.setOnClickListener { sendCommand("alarm") }
        view.findViewById<View>(R.id.cmd_locate)?.setOnClickListener { sendCommand("locate") }
        view.findViewById<View>(R.id.cmd_sos)?.setOnClickListener { confirmSOS() }

        tvViewAll.setOnClickListener {
            (activity as? DashboardActivity)?.navigateToTab(R.id.nav_alerts)
        }

        // Battery-optimization attention card: visible only when the OS is
        // still allowed to kill Magneetar's background services. Tapping it
        // routes straight to the system exemption dialog.
        view.findViewById<View>(R.id.card_battery_opt)?.setOnClickListener {
            OEMUtils.requestBatteryOptimizationExemption(requireContext())
        }
        syncBatteryCard(view)

        loadDevices()
        loadActivity()
        refreshHandler.postDelayed(refreshRunnable, REFRESH_INTERVAL)
    }

    override fun onResume() {
        super.onResume()
        loadDevices()
        // Re-check on return from system settings — the user may have just
        // granted (or revoked) the exemption.
        view?.let { syncBatteryCard(it) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        refreshHandler.removeCallbacks(refreshRunnable)
    }

    /** Show the attention card only when background runs are not exempted. */
    private fun syncBatteryCard(view: View) {
        val card = view.findViewById<View>(R.id.card_battery_opt) ?: return
        card.visibility = if (OEMUtils.isBatteryOptimizationWhitelisted(requireContext())) {
            View.GONE
        } else {
            View.VISIBLE
        }
    }

    private fun loadDevices() {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(requireContext())

        if (serverUrl.isEmpty() || userToken.isEmpty()) {
            // Nothing is known yet, so show nothing as fact.
            tvSystemStatus.text = "NOT SIGNED IN"
            tvSystemStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            dotSystemStatus.visibility = View.GONE
            tvDeviceName.text = "Not signed in"
            tvDeviceModel.text = "Sign in to see your phones"
            tvDeviceCount.text = "— devices"
            tvDeviceStatusBadge.text = "—"
            tvDeviceStatusBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            tvBattery.text = "—"
            tvLocation.text = "—"
            tvDeviceStatusBadge.visibility = View.GONE
            tvScoreIssues.text = "Nothing to score yet"
            setQuickActionsEnabled(false)
            setCheckRow(tvScoreTracking, "● Tracking unknown", null)
            setCheckRow(tvScoreImei, "● IMEI unknown", null)
            tvTransferDevice.visibility = View.GONE
            return
        }

        val request = Request.Builder()
            .url("$serverUrl/api/dashboard/devices")
            .addHeader("Authorization", "Bearer $userToken")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: return
                activity?.runOnUiThread {
                    try {
                        val json = JSONObject(body)
                        val arr = json.optJSONArray("devices") ?: return@runOnUiThread

                        if (arr.length() == 0) {
                            tvSystemStatus.text = "NO DEVICE"
                            tvSystemStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                            dotSystemStatus.visibility = View.GONE
                            tvBattery.text = "—"
                            tvLocation.text = "—"
                            tvDeviceStatusBadge.visibility = View.GONE
                            tvScoreIssues.text = "No phone linked, so nothing to score"
                            tvScoreValue.text = "—"
                            tvScoreLabel.text = "NO DEVICE"
                            setQuickActionsEnabled(false)
                            setCheckRow(tvScoreTracking, "● No phone to track", false)
                            setCheckRow(tvScoreImei, "● IMEI unknown", null)
                            val linkedElsewhere = prefs.getBoolean("device_linked_elsewhere", false)
                            tvTransferDevice.visibility = if (linkedElsewhere) View.VISIBLE else View.GONE
                            if (linkedElsewhere) {
                                tvDeviceName.text = "Linked to another account"
                                tvDeviceModel.text = "This phone is not on this account yet"
                            } else {
                                tvDeviceName.text = "No device linked"
                                tvDeviceModel.text = "Install Magneetar on your device"
                            }
                            tvDeviceCount.text = "0 devices"
                            tvDeviceStatusBadge.text = "OFFLINE"
                            tvDeviceStatusBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_offline))
                            return@runOnUiThread
                        }

                        tvTransferDevice.visibility = View.GONE

                        tvDeviceStatusBadge.visibility = View.VISIBLE
                        setQuickActionsEnabled(true)
                        val device = arr.getJSONObject(0)
                        // optString returns the text "null" for a JSON null,
                        // so an unnamed phone used to show "null" as its name.
                        val name = device.optString("alias")
                            .takeIf { it.isNotBlank() && it != "null" }
                            ?: device.optString("model").takeIf { it.isNotBlank() && it != "null" }
                            ?: "This phone"
                        val model = device.optString("model", "")
                        val isOnline = device.optBoolean("is_online", false)
                        val battery = device.optInt("battery_percent", -1)
                        val lat = device.optDouble("lat", 0.0)
                        val lng = device.optDouble("lng", 0.0)

                        tvDeviceName.text = name
                        tvDeviceModel.text = model
                        tvDeviceCount.text = "${arr.length()} device${if (arr.length() > 1) "s" else ""}"

                        if (isOnline) {
                            tvSystemStatus.text = "SYS ACTIVE"
                            tvSystemStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_online))
                            tvDeviceStatusBadge.text = "SECURED"
                            tvDeviceStatusBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_online))
                        } else {
                            tvSystemStatus.text = "OFFLINE"
                            tvSystemStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_offline))
                            tvDeviceStatusBadge.text = "OFFLINE"
                            tvDeviceStatusBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_offline))
                        }
                        dotSystemStatus.setBackgroundResource(if (isOnline) R.drawable.dot_green else R.drawable.dot_red)
                        dotSystemStatus.visibility = View.VISIBLE
                        setCheckRow(tvScoreTracking, if (isOnline) "● Tracking active" else "● Tracking offline", isOnline)

                        tvBattery.text = if (battery >= 0) "$battery%" else "—"

                        if (lat != 0.0 && lng != 0.0) {
                            tvLocation.text = String.format("%.4f°N %.4f°E", lat, lng)
                        } else {
                            tvLocation.text = "Awaiting location fix"
                        }

                        updateSecurityScore(isOnline, battery)

                        // Save for police report
                        prefs.edit()
                            .putFloat("last_lat", lat.toFloat())
                            .putFloat("last_lng", lng.toFloat())
                            .putString("device_model", model)
                            .putString("device_name", name)
                            .apply()

                    } catch (_: Exception) {}
                }
            }
        })
    }

    /**
     * Quick actions act on a linked phone. With no phone they can only fail,
     * so dim them and say why instead of pretending the tap did something.
     */
    private fun setQuickActionsEnabled(enabled: Boolean) {
        val view = view ?: return
        for (id in intArrayOf(R.id.cmd_lock, R.id.cmd_alarm, R.id.cmd_locate, R.id.cmd_sos)) {
            view.findViewById<View>(id)?.apply {
                alpha = if (enabled) 1f else 0.35f
                isClickable = enabled
                isFocusable = enabled
            }
        }
    }

    /**
     * One check row: green when true, grey when unknown, warning when false.
     * `null` means the app has no real answer yet, so it must not claim one.
     */
    private fun setCheckRow(tv: TextView, text: String, ok: Boolean?) {
        tv.text = text
        val color = when (ok) {
            true -> R.color.status_online
            false -> R.color.alert_warning
            null -> R.color.text_secondary
        }
        tv.setTextColor(ContextCompat.getColor(requireContext(), color))
    }

    private fun updateSecurityScore(isOnline: Boolean, battery: Int) {
        var score = 0
        // Name each finding: "3 Device Alerts" claimed alerts the server never
        // sent, and a bare count says nothing about what is wrong.
        val findings = mutableListOf<String>()

        // IMEI: Android 10+ hides it from normal apps, so ask the phone, not a
        // constant. An empty value is a real finding (no IMEI on the server).
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val hasImei = (prefs.getString("device_imei", "") ?: "").isNotEmpty()
        var issues = 0
        if (hasImei) {
            score += 30
            setCheckRow(tvScoreImei, "● IMEI read", true)
        } else {
            // IMEI already has its own row, so it is counted but not repeated
            // in the summary line below it.
            issues++
            setCheckRow(tvScoreImei, "● IMEI not available", false)
        }
        if (isOnline) score += 30 else { issues++; findings += "phone offline" }
        if (battery > 20) score += 20 else if (battery > 0) score += 10 else { issues++; findings += "battery low" }
        val lastLat = prefs.getFloat("last_lat", 0f)
        if (lastLat != 0f) score += 20 else { issues++; findings += "no location fix" }

        progressScore.setScore(score)
        tvScoreValue.text = "$score"
        tvScoreValue.setTextColor(ContextCompat.getColor(requireContext(),
            if (score >= 80) R.color.status_online else if (score >= 50) R.color.alert_warning else R.color.alert_critical))
        tvScoreLabel.text = if (score >= 80) "PROTECTED" else if (score >= 50) "PARTIAL" else "AT RISK"
        tvScoreLabel.setTextColor(ContextCompat.getColor(requireContext(),
            if (score >= 80) R.color.status_online else if (score >= 50) R.color.alert_warning else R.color.alert_critical))

        if (issues == 0) {
            tvScoreIssues.text = "All systems operational"
            tvScoreAlert.visibility = View.GONE
        } else {
            tvScoreIssues.text = "$issues issue${if (issues > 1) "s" else ""} ${if (issues > 1) "require" else "requires"} attention"
            if (findings.isEmpty()) {
                tvScoreAlert.visibility = View.GONE
            } else {
                tvScoreAlert.visibility = View.VISIBLE
                tvScoreAlert.text = "● " + findings.joinToString(" · ")
            }
        }
    }

    private fun loadActivity() {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(requireContext())
        if (serverUrl.isEmpty() || userToken.isEmpty()) return

        val request = Request.Builder()
            .url("$serverUrl/api/dashboard/alerts")
            .addHeader("Authorization", "Bearer $userToken")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: return
                activity?.runOnUiThread {
                    try {
                        val json = JSONObject(body)
                        val arr = json.optJSONArray("alerts")
                        if (arr == null || arr.length() == 0) {
                            tvEmptyActivity.visibility = View.VISIBLE
                        } else {
                            tvEmptyActivity.visibility = View.GONE
                        }
                    } catch (_: Exception) {}
                }
            }
        })
    }

    private fun sendCommand(command: String) {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(requireContext())
        val deviceId = prefs.getString("selected_device_id", "") ?: ""

        if (serverUrl.isEmpty() || userToken.isEmpty() || deviceId.isEmpty()) return

        val body = JSONObject().apply {
            put("device_id", deviceId)
            put("command", command)
        }.toString()
        val request = Request.Builder()
            .url("$serverUrl/api/dashboard/command")
            .addHeader("Authorization", "Bearer $userToken")
            .addHeader("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {
                activity?.runOnUiThread {
                    val msg = if (response.isSuccessful) "✓ $command sent" else "✗ Failed"
                    tvEmptyActivity.text = msg
                    tvEmptyActivity.visibility = View.VISIBLE
                    tvEmptyActivity.postDelayed({ tvEmptyActivity.visibility = View.GONE }, 3000)
                }
            }
        })
    }

    private fun confirmSOS() {
        AlertDialog.Builder(requireContext())
            .setTitle("SOS Alert")
            .setMessage(
                "This alerts your family circle, sounds the alarm on the selected " +
                    "device and captures evidence for 10 minutes. Continue?"
            )
            // "siren" is not a server command (VALID_COMMANDS has "alarm"), so
            // the old payload was rejected outright and the tile did nothing.
            .setPositiveButton("Send SOS") { _, _ ->
                // PanicService does the family alert, live GPS and evidence;
                // nothing ever started it, so the SOS tile only ever sent a
                // command it could not spell correctly.
                PanicService.start(requireContext())
                sendCommand("alarm")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
