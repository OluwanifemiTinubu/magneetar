package com.magneetar.app

import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

class SecurityFragment : Fragment() {

    private lateinit var tvSecurityScore: TextView
    private lateinit var progressSecurityScore: ScoreRingView
    private lateinit var tvDeviceAdminStatus: TextView
    private lateinit var tvImeiValue: TextView
    private lateinit var tvTrackingStatus: TextView
    private lateinit var tvEncryptionStatus: TextView
    private lateinit var tvAuthStatus: TextView
    private lateinit var layoutImei: View
    private lateinit var layoutDeviceAdmin: LinearLayout
    private lateinit var btnToggleAdmin: TextView
    private lateinit var btnEmergencyWipe: TextView
    private lateinit var btnPoliceReport: TextView
    private lateinit var btnPanicAlert: TextView

    private val client = OkHttpClient.Builder().build()
    private val adminReceiver by lazy { ComponentName(requireContext(), AdminReceiver::class.java) }
    private lateinit var dpm: DevicePolicyManager

    private val adminLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { updateDeviceAdminStatus() }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_security, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dpm = requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        tvSecurityScore = view.findViewById(R.id.tvSecurityScore)
        progressSecurityScore = view.findViewById(R.id.progressSecurityScore)
        tvDeviceAdminStatus = view.findViewById(R.id.tvDeviceAdminStatus)
        tvImeiValue = view.findViewById(R.id.tvImeiValue)
        tvTrackingStatus = view.findViewById(R.id.tvTrackingStatus)
        tvEncryptionStatus = view.findViewById(R.id.tvEncryptionStatus)
        tvAuthStatus = view.findViewById(R.id.tvAuthStatus)
        layoutImei = view.findViewById(R.id.layoutImei)
        layoutDeviceAdmin = view.findViewById(R.id.layoutDeviceAdmin)
        btnToggleAdmin = view.findViewById(R.id.btnToggleAdmin)
        btnEmergencyWipe = view.findViewById(R.id.btnEmergencyWipe)
        btnPoliceReport = view.findViewById(R.id.btnPoliceReport)
        btnPanicAlert = view.findViewById(R.id.btnPanicAlert)

        updateDeviceAdminStatus()
        loadSecurityData()
        setupActions()
    }

    private fun setupActions() {
        layoutImei.setOnClickListener {
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val imei = tvImeiValue.text.toString()
            if (imei != "Loading..." && imei != "Not available" && !imei.startsWith("Hashed")) {
                clipboard.setPrimaryClip(ClipData.newPlainText("IMEI", imei))
                Toast.makeText(requireContext(), "IMEI copied", Toast.LENGTH_SHORT).show()
            }
        }

        layoutDeviceAdmin.setOnClickListener {
            if (dpm.isAdminActive(adminReceiver)) {
                dpm.removeActiveAdmin(adminReceiver)
            } else {
                val intent = android.content.Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                    putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminReceiver)
                    putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Magneetar requires Device Admin to prevent unauthorized app removal.")
                }
                adminLauncher.launch(intent)
            }
            updateDeviceAdminStatus()
        }

        btnToggleAdmin.setOnClickListener { layoutDeviceAdmin.performClick() }

        btnEmergencyWipe.setOnClickListener {
            // Truth in the dialog: without Device Admin the server-side wipe
            // command can only clear app-private data — it cannot factory
            // reset. Say so BEFORE the user confirms, and require the account
            // password (server-side step-up re-auth for destructive commands).
            val adminActive = dpm.isAdminActive(adminReceiver)
            val wipeScope = if (adminActive)
                "This will factory-reset the device. ALL data will be erased. This action is IRREVERSIBLE."
            else
                "Device Admin is OFF: a factory reset is NOT possible. Only Magneetar's app data will be cleared (use Google Find My Device for a full wipe)."

            val passwordInput = EditText(requireContext()).apply {
                hint = "Account password (required)"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Emergency Wipe")
                .setMessage(wipeScope)
                .setView(passwordInput)
                .setPositiveButton("WIPE DEVICE") { _, _ ->
                    val password = passwordInput.text.toString()
                    if (password.isBlank()) {
                        Toast.makeText(requireContext(), "Password required to confirm wipe", Toast.LENGTH_LONG).show()
                    } else {
                        executeEmergencyCommand("wipe", password)
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        btnPoliceReport.setOnClickListener {
            val reportBody = """
                DEVICE SECURITY REPORT
                =====================
                IMEI: ${tvImeiValue.text}
                Time: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())}
                Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}
                Status: Stolen - Remote Tracking Active

                Please present this report at your nearest police station.
                Magneetar is actively tracking this device.
            """.trimIndent()
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Police Report", reportBody))
            Toast.makeText(requireContext(), "Report copied to clipboard", Toast.LENGTH_LONG).show()
        }

        btnPanicAlert.setOnClickListener {
            // The device's real command is 'alarm' — 'siren' would be rejected
            // by the server's command validator.
            executeEmergencyCommand("alarm")
        }
    }

    /**
     * Issue a command to the selected device via the dashboard command API.
     *
     * Fixed 2026-09-18: this used to POST {command_type, target_device_id} to
     * /api/commands/send — an endpoint that does not exist on the server and a
     * payload its real endpoint (/api/dashboard/command) would reject. Both
     * OkHttp callbacks were empty, so the panic siren and emergency wipe
     * buttons did nothing while the UI implied success.
     */
    private fun executeEmergencyCommand(command: String, password: String? = null) {
        // "mt" is the app-wide store (sign-in and TrackingService write it);
        // "mt_session" was never written by anything, so server_url and
        // selected_device_id always resolved empty and these buttons silently
        // refused to send anything.
        val prefs = requireContext().getSharedPreferences("mt", Context.MODE_PRIVATE)
        val token = TokenVault.accessToken(requireContext())
        val deviceId = prefs.getString("selected_device_id", "") ?: ""
        val serverUrl = prefs.getString("server_url", "") ?: ""
        if (serverUrl.isEmpty() || token.isEmpty() || deviceId.isEmpty()) {
            Toast.makeText(requireContext(), "Not signed in or no device selected", Toast.LENGTH_LONG).show()
            return
        }

        val requestBody = JSONObject().apply {
            put("device_id", deviceId)
            put("command", command)
            if (command == "wipe") {
                put("params", "CONFIRMED_WIPE")
                put("password", password ?: "")
            }
        }

        val request = Request.Builder()
            .url("$serverUrl/api/dashboard/command")
            .addHeader("Authorization", "Bearer $token")
            .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!isAdded) return
                requireActivity().runOnUiThread {
                    Toast.makeText(requireContext(), "Network error: command not sent (${e.message ?: "offline"})", Toast.LENGTH_LONG).show()
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val bodyStr = try { response.body?.string() } catch (_: Exception) { null }
                val code = response.code
                if (!isAdded) return
                requireActivity().runOnUiThread {
                    when {
                        code == 200 && bodyStr != null && command == "wipe" ->
                            Toast.makeText(requireContext(), "Wipe command queued — it runs when the device next connects", Toast.LENGTH_LONG).show()
                        code == 200 ->
                            Toast.makeText(requireContext(), "Command sent to device", Toast.LENGTH_SHORT).show()
                        code == 401 ->
                            Toast.makeText(requireContext(), "Wrong password — wipe not issued", Toast.LENGTH_LONG).show()
                        code == 429 ->
                            Toast.makeText(requireContext(), "Too many attempts — wait a moment and retry", Toast.LENGTH_LONG).show()
                        bodyStr != null -> {
                            val detail = try { JSONObject(bodyStr).optString("detail", "Command rejected") } catch (_: Exception) { "Command rejected" }
                            Toast.makeText(requireContext(), detail, Toast.LENGTH_LONG).show()
                        }
                        else ->
                            Toast.makeText(requireContext(), "Command rejected (HTTP $code)", Toast.LENGTH_LONG).show()
                    }
                }
            }
        })
    }

    private fun updateDeviceAdminStatus() {
        if (!isAdded) return
        val isActive = dpm.isAdminActive(adminReceiver)
        tvDeviceAdminStatus.text = if (isActive) "Active" else "Inactive"
        tvDeviceAdminStatus.setTextColor(
            resources.getColor(if (isActive) R.color.status_green else R.color.status_yellow, null)
        )
        btnToggleAdmin.text = if (isActive) "DEACTIVATE" else "ACTIVATE"
        btnToggleAdmin.setTextColor(
            resources.getColor(if (isActive) R.color.status_yellow else R.color.accent_aubergine, null)
        )
    }

    private fun loadSecurityData() {
        // The server stores only a one-way IMEI hash (imei_hash) — plaintext
        // IMEIs are deliberately never persisted or returned. Showing a
        // fetching spinner here used to hit a nonexistent endpoint and leave
        // "Loading..." forever; state the privacy guarantee instead.
        tvImeiValue.text = "Hashed on device — not stored"

        // Update status indicators. Ask the service itself: the old code read
        // a "tracking_enabled" boolean from an unwritten prefs file, so this
        // always showed Inactive and capped the security score 25 points low.
        val isTracking = TrackingService.isRunning
        val hasPin = requireContext().getSharedPreferences("mt_security", 0).getString("pin_hash", null) != null
        tvTrackingStatus.text = if (isTracking) "Active" else "Inactive"
        tvTrackingStatus.setTextColor(resources.getColor(if (isTracking) R.color.status_green else R.color.status_yellow, null))
        // Say what is actually encrypted: the session token lives in the
        // Android Keystore (AES-GCM). App prefs and media are not encrypted
        // on the phone, so "AES-256 Enabled" claimed more than the app does.
        val hasSession = TokenVault.accessToken(requireContext()).isNotEmpty()
        tvEncryptionStatus.text = if (hasSession) "Keystore (session token)" else "No session token"
        tvEncryptionStatus.setTextColor(
            resources.getColor(if (hasSession) R.color.status_green else R.color.status_yellow, null)
        )
        // Only an app PIN is checked here — biometrics are not enrolled by
        // Magneetar itself, so the old "Biometric + PIN" label claimed more.
        tvAuthStatus.text = if (hasPin) "App PIN set" else "No app PIN"
        tvAuthStatus.setTextColor(resources.getColor(if (hasPin) R.color.status_green else R.color.status_yellow, null))

        updateSecurityScore(isTracking, dpm.isAdminActive(adminReceiver))
    }

    /**
     * Same four checks and the same weights as the Home screen (SecurityScore),
     * so both screens show one number for the same phone. The old version had
     * its own formula and opened at a fixed 30, which disagreed with Home.
     */
    private fun updateSecurityScore(tracking: Boolean, adminActive: Boolean) {
        val prefs = requireContext().getSharedPreferences("mt", Context.MODE_PRIVATE)
        val score = SecurityScore.of(
            SecurityScore.Inputs(
                tracking = tracking,
                adminActive = adminActive,
                hasLocation = prefs.getFloat("last_lat", 0f) != 0f,
                batteryOk = prefs.getInt("last_battery", -1) > 20,
            )
        )
        tvSecurityScore.text = "$score"
        progressSecurityScore.setScore(score)
        tvSecurityScore.setTextColor(
            resources.getColor(
                when {
                    score >= 80 -> R.color.status_online
                    score >= 50 -> R.color.alert_warning
                    else -> R.color.alert_critical
                },
                null
            )
        )
    }
}
