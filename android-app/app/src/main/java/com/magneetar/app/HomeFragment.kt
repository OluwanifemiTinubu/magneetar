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
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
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
    private lateinit var ivShieldStatus: ImageView
    private lateinit var tvStatusTitle: TextView
    private lateinit var tvStatusLine: TextView
    private lateinit var tvCheckTracking: TextView
    private lateinit var tvCheckAdmin: TextView
    private lateinit var tvCheckLocation: TextView
    private lateinit var tvCheckBattery: TextView
    private lateinit var tvScoreValue: TextView
    private lateinit var tvScoreLabel: TextView
    private lateinit var tvScoreIssues: TextView
    private lateinit var tvScoreAlert: TextView
    private lateinit var tvScoreTracking: TextView
    private lateinit var dotSystemStatus: View
    private lateinit var progressScore: ScoreRingView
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
        ivShieldStatus = view.findViewById(R.id.iv_shield_status)
        tvStatusTitle = view.findViewById(R.id.tv_status_title)
        tvStatusLine = view.findViewById(R.id.tv_status_line)
        tvCheckTracking = view.findViewById(R.id.tv_check_tracking)
        tvCheckAdmin = view.findViewById(R.id.tv_check_admin)
        tvCheckLocation = view.findViewById(R.id.tv_check_location)
        tvCheckBattery = view.findViewById(R.id.tv_check_battery)
        tvScoreValue = view.findViewById(R.id.tv_score_value)
        tvScoreLabel = view.findViewById(R.id.tv_score_label)
        tvScoreIssues = view.findViewById(R.id.tv_score_issues)
        tvScoreAlert = view.findViewById(R.id.tv_score_alert)
        tvScoreTracking = view.findViewById(R.id.tv_score_tracking)
        dotSystemStatus = view.findViewById(R.id.dot_system_status)
        progressScore = view.findViewById(R.id.progress_score)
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

        // Quick actions. Lock and alarm live on the dashboard only, so this
        // screen keeps the two actions a person needs on the phone in hand.
        // "locate" is not a server command; the validator accepts
        // "location_burst", so the old tile was rejected every time.
        view.findViewById<View>(R.id.cmd_locate)?.setOnClickListener { sendCommand("location_burst") }
        view.findViewById<View>(R.id.cmd_sos)?.setOnClickListener { confirmSOS() }

        // Spec v2 status actions, driven by real checks.
        view.findViewById<View>(R.id.btn_test_protection)?.setOnClickListener {
            loadDevices()
            loadActivity()
            Toast.makeText(requireContext(), "Re-checking protection…", Toast.LENGTH_SHORT).show()
        }
        view.findViewById<View>(R.id.btn_lost_phone)?.setOnClickListener { confirmSOS() }

        // Remote photo & audio: show the state the capture service really
        // reports, and let the owner arm it from this visible screen. Android
        // refuses a camera/microphone service start while the app is hidden,
        // so an open screen is the only legal moment.
        view.findViewById<View>(R.id.btn_arm_capture)?.setOnClickListener {
            armRemoteCaptureFromHome()
        }
        syncCaptureCard(view)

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
        // The capture state changes while the app is away, so read it again.
        view?.let { syncCaptureCard(it) }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        refreshHandler.removeCallbacks(refreshRunnable)
    }

    /**
     * Start both capture watches from this visible screen.
     *
     * A missing grant sends the owner to the permission screen instead of a
     * silent no-op. Every failure lands in MediaCaptureService.lastArmError,
     * which the card below shows as the real reason.
     */
    private fun armRemoteCaptureFromHome() {
        val ctx = requireContext()
        if (!FeatureFlags.SILENT_CAPTURE_ENABLED) return
        if (!PermissionHelper.hasCamera(ctx) || !PermissionHelper.hasMic(ctx)) {
            startActivity(Intent(ctx, PermissionsActivity::class.java))
            return
        }
        try {
            ContextCompat.startForegroundService(
                ctx,
                Intent(ctx, MediaCaptureService::class.java).setAction(MediaCaptureService.ACTION_ARM),
            )
        } catch (_: Exception) { /* the card shows the reason */ }
        try {
            ContextCompat.startForegroundService(
                ctx,
                Intent(ctx, ArmedAudioService::class.java).setAction(ArmedAudioService.ACTION_ARM),
            )
        } catch (_: Exception) { /* the audio watch is optional */ }
        Toast.makeText(ctx, "Arming remote capture…", Toast.LENGTH_SHORT).show()
        // The service starts on another thread; paint the true state after it.
        refreshHandler.postDelayed({ this@HomeFragment.view?.let { syncCaptureCard(it) } }, 800)
    }

    /** Paint the real capture state. Never claim capture works when it does not. */
    private fun syncCaptureCard(view: View) {
        val state = view.findViewById<TextView>(R.id.tv_capture_state) ?: return
        val hint = view.findViewById<TextView>(R.id.tv_capture_hint) ?: return
        val button = view.findViewById<Button>(R.id.btn_arm_capture) ?: return
        val ctx = requireContext()

        if (!FeatureFlags.SILENT_CAPTURE_ENABLED) {
            state.text = "Not in this build"
            state.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            hint.text = "Store builds leave remote photo and audio capture out."
            button.visibility = View.GONE
            return
        }

        button.visibility = View.VISIBLE
        val missingGrants = !PermissionHelper.hasCamera(ctx) || !PermissionHelper.hasMic(ctx)
        val error = MediaCaptureService.lastArmError(ctx)

        when {
            MediaCaptureService.isArmed -> {
                state.text = "Armed"
                state.setTextColor(ContextCompat.getColor(ctx, R.color.status_online))
                hint.text =
                    "Ready. A photo or audio command from the dashboard runs with no tap on the phone."
                button.text = "Armed — check again"
            }
            missingGrants -> {
                state.text = "Off"
                state.setTextColor(ContextCompat.getColor(ctx, R.color.alert_warning))
                hint.text = "Allow Camera and Microphone first. The button opens the permission screen."
                button.text = "Allow Camera & Microphone"
            }
            error != null -> {
                state.text = "Off"
                state.setTextColor(ContextCompat.getColor(ctx, R.color.alert_warning))
                hint.text = "Android refused the start: $error"
                button.text = "Try to arm again"
            }
            else -> {
                state.text = "Off"
                state.setTextColor(ContextCompat.getColor(ctx, R.color.alert_warning))
                hint.text = "Tap the button while this screen is open to arm it."
                button.text = "Arm remote capture"
            }
        }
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
            ivShieldStatus.setColorFilter(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            tvStatusTitle.text = "NOT SIGNED IN"
            tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            tvStatusLine.text = "Sign in to see your phone"
            tvCheckTracking.text = "—"
            tvCheckAdmin.text = "—"
            tvCheckLocation.text = "—"
            tvCheckBattery.text = "—"
            tvDeviceName.text = "Not signed in"
            tvDeviceModel.text = "Sign in to see your phones"
            tvDeviceStatusBadge.text = "—"
            tvDeviceStatusBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            tvBattery.text = "—"
            tvLocation.text = "—"
            tvDeviceStatusBadge.visibility = View.GONE
            tvScoreIssues.text = "Nothing to score yet"
            setQuickActionsEnabled(false)
            setCheckRow(tvScoreTracking, "● Tracking unknown", null)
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
                            ivShieldStatus.setColorFilter(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                            tvStatusTitle.text = "NO DEVICE"
                            tvStatusTitle.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
                            tvStatusLine.text = "No phone linked yet"
                            tvCheckTracking.text = "—"
                            tvCheckAdmin.text = "—"
                            tvCheckLocation.text = "—"
                            tvCheckBattery.text = "—"
                            dotSystemStatus.visibility = View.GONE
                            tvBattery.text = "—"
                            tvLocation.text = "—"
                            tvDeviceStatusBadge.visibility = View.GONE
                            tvScoreIssues.text = "No phone linked, so nothing to score"
                            tvScoreValue.text = "—"
                            tvScoreLabel.text = "NO DEVICE"
                            setQuickActionsEnabled(false)
                            setCheckRow(tvScoreTracking, "● No phone to track", false)
                            val linkedElsewhere = prefs.getBoolean("device_linked_elsewhere", false)
                            tvTransferDevice.visibility = if (linkedElsewhere) View.VISIBLE else View.GONE
                            if (linkedElsewhere) {
                                tvDeviceName.text = "Linked to another account"
                                tvDeviceModel.text = "This phone is not on this account yet"
                            } else {
                                tvDeviceName.text = "No device linked"
                                tvDeviceModel.text = "Install Magneetar on your device"
                            }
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

                        // Save for the police report, for the quick actions
                        // (they need the device id) and for the score shown on
                        // the Security screen.
                        prefs.edit()
                            .putFloat("last_lat", lat.toFloat())
                            .putFloat("last_lng", lng.toFloat())
                            .putString("device_model", model)
                            .putString("device_name", name)
                            .putString("selected_device_id", device.optString("id"))
                            .putInt("last_battery", battery)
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
        for (id in intArrayOf(R.id.cmd_locate, R.id.cmd_sos)) {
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
    private fun setCheckPanelRow(tv: TextView, ok: Boolean?) {
        tv.text = when (ok) {
            true -> "Pass"
            false -> "Fail"
            null -> "Checking"
        }
        val color = when (ok) {
            true -> R.color.status_online
            false -> R.color.alert_warning
            null -> R.color.text_secondary
        }
        tv.setTextColor(ContextCompat.getColor(requireContext(), color))
    }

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
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val lastLat = prefs.getFloat("last_lat", 0f)
        val adminActive = PermissionHelper.isDeviceAdmin(requireContext())
        val hasLocation = lastLat != 0f
        val batteryOk = battery > 20

        // One scorer for Home and Security (see SecurityScore) so the two
        // screens can never disagree about the same phone.
        val score = SecurityScore.of(
            SecurityScore.Inputs(
                tracking = isOnline,
                adminActive = adminActive,
                hasLocation = hasLocation,
                batteryOk = batteryOk,
            )
        )

        progressScore.setScore(score)
        tvScoreValue.text = "$score"

        // Spec v2 status card + checks panel, driven by real state.
        val protected = score >= 80
        ivShieldStatus.setImageResource(R.drawable.ic_shield)
        ivShieldStatus.setColorFilter(
            ContextCompat.getColor(requireContext(), if (protected) R.color.status_online else R.color.alert_warning)
        )
        tvStatusTitle.text = SecurityScore.label(score)
        tvStatusTitle.setTextColor(
            ContextCompat.getColor(requireContext(), if (protected) R.color.status_online else R.color.alert_warning)
        )
        tvStatusLine.text = if (protected) "All checks pass" else "${4 - score / 25} of 4 checks fail"

        setCheckPanelRow(tvCheckTracking, isOnline)
        setCheckPanelRow(tvCheckAdmin, adminActive)
        setCheckPanelRow(tvCheckLocation, hasLocation)
        setCheckPanelRow(tvCheckBattery, batteryOk)
        val scoreColor = when {
            score >= 80 -> R.color.status_online
            score >= 50 -> R.color.alert_warning
            else -> R.color.alert_critical
        }
        tvScoreValue.setTextColor(ContextCompat.getColor(requireContext(), scoreColor))
        tvScoreLabel.text = SecurityScore.label(score)
        tvScoreLabel.setTextColor(ContextCompat.getColor(requireContext(), scoreColor))

        val findings = mutableListOf<String>()
        if (!isOnline) findings += "phone offline"
        if (!adminActive) findings += "Device Admin off"
        if (!hasLocation) findings += "no location fix"
        if (battery in 1..20) findings += "battery low"

        if (findings.isEmpty()) {
            tvScoreIssues.text = "All four checks pass"
            tvScoreAlert.visibility = View.GONE
        } else {
            tvScoreIssues.text = "${findings.size} of 4 checks fail"
            tvScoreAlert.visibility = View.VISIBLE
            tvScoreAlert.text = "● " + findings.joinToString(" · ")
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
        // Fall back to this phone's own id: the list reply may not have set
        // the selection yet on a cold start.
        val deviceId = prefs.getString("selected_device_id", "")
            ?.takeIf { it.isNotEmpty() }
            ?: prefs.getString("device_id", "") ?: ""

        if (serverUrl.isEmpty() || userToken.isEmpty() || deviceId.isEmpty()) {
            Toast.makeText(requireContext(), "Sign in and link a phone first", Toast.LENGTH_SHORT).show()
            return
        }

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
                val text = response.body?.string() ?: ""
                activity?.runOnUiThread {
                    // Never report success for a rejected command: show the
                    // server's reason instead.
                    val msg = if (response.isSuccessful) {
                        "$command sent to the phone"
                    } else {
                        val detail = try {
                            JSONObject(text).optString("detail")
                        } catch (_: Exception) {
                            ""
                        }
                        "$command failed" + if (detail.isEmpty()) "" else ": $detail"
                    }
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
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
