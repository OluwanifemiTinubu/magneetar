package com.magneetar.app.ui

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.magneetar.app.AdminReceiver
import com.magneetar.app.MainActivity
import com.magneetar.app.R
import com.magneetar.app.TokenVault
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Settings screen — premium card-based layout with account, protection, actions, logout.
 */
class SettingsFragment : Fragment() {

    private lateinit var tvUserName: TextView
    private lateinit var tvUserEmail: TextView
    private lateinit var tvUserTier: TextView
    private lateinit var tvAdminStatus: TextView
    private lateinit var tvTrackingStatus: TextView

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_settings, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvUserName = view.findViewById(R.id.tv_user_name)
        tvUserEmail = view.findViewById(R.id.tv_user_email)
        tvUserTier = view.findViewById(R.id.tv_user_tier)
        tvAdminStatus = view.findViewById(R.id.tv_admin_status)
        tvTrackingStatus = view.findViewById(R.id.tv_tracking_status)

        loadProfile()
        updateProtectionStatus()

        view.findViewById<LinearLayout>(R.id.btn_create_circle)?.setOnClickListener { createCircle() }
        view.findViewById<LinearLayout>(R.id.btn_join_circle)?.setOnClickListener { joinCircle() }
        view.findViewById<LinearLayout>(R.id.btn_battery)?.setOnClickListener { requestBatteryOptimization() }
        view.findViewById<LinearLayout>(R.id.btn_open_dashboard)?.setOnClickListener { openDashboard() }
        view.findViewById<LinearLayout>(R.id.btn_logout)?.setOnClickListener { confirmLogout() }
    }

    override fun onResume() {
        super.onResume()
        updateProtectionStatus()
    }

    private fun loadProfile() {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(requireContext())

        if (serverUrl.isEmpty() || userToken.isEmpty()) {
            tvUserName.text = "Not signed in"
            return
        }

        val request = Request.Builder()
            .url("$serverUrl/api/auth/me")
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
                        tvUserName.text = json.optString("full_name", json.optString("username", "User"))
                        tvUserEmail.text = json.optString("email", "")
                        val tier = json.optString("tier", "free")
                        tvUserTier.text = "${tier.replaceFirstChar { it.uppercase() }} Tier"
                    } catch (_: Exception) {}
                }
            }
        })
    }

    private fun updateProtectionStatus() {
        val isDeviceAdmin = try {
            val dpm = requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val adminComponent = ComponentName(requireContext(), AdminReceiver::class.java)
            dpm.isAdminActive(adminComponent)
        } catch (_: Exception) { false }

        tvAdminStatus.text = if (isDeviceAdmin) "Active" else "Inactive"
        tvAdminStatus.setTextColor(ContextCompat.getColor(requireContext(),
            if (isDeviceAdmin) R.color.status_online else R.color.status_offline))

        tvTrackingStatus.text = "Active"
        tvTrackingStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_online))
    }

    private fun createCircle() {
        val input = android.widget.EditText(requireContext()).apply {
            hint = "Circle name"
            setPadding(64, 32, 64, 32)
        }

        AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
            .setTitle("Create Circle")
            .setMessage("Enter a name for your circle (family, friends, etc.)")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) doCreateCircle(name)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun doCreateCircle(name: String) {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(requireContext())

        val body = JSONObject().apply { put("name", name) }.toString()
        val request = Request.Builder()
            .url("$serverUrl/api/circles")
            .addHeader("Authorization", "Bearer $userToken")
            .addHeader("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {
                activity?.runOnUiThread {
                    if (response.isSuccessful) {
                        val resp = JSONObject(response.body?.string() ?: "{}")
                        val inviteCode = resp.optString("invite_code", "")
                        AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                            .setTitle("Circle Created")
                            .setMessage("Share this invite code:\n\n$inviteCode")
                            .setPositiveButton("OK", null)
                            .show()
                    } else {
                        AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                            .setTitle("Error")
                            .setMessage("Could not create circle. You may need a paid plan.")
                            .setPositiveButton("OK", null)
                            .show()
                    }
                }
            }
        })
    }

    private fun joinCircle() {
        val input = android.widget.EditText(requireContext()).apply {
            hint = "Invite code"
            setPadding(64, 32, 64, 32)
        }

        AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
            .setTitle("Join Circle")
            .setMessage("Enter the invite code shared with you")
            .setView(input)
            .setPositiveButton("Join") { _, _ ->
                val code = input.text.toString().trim()
                if (code.isNotEmpty()) doJoinCircle(code)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun doJoinCircle(code: String) {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(requireContext())

        val body = JSONObject().apply { put("invite_code", code) }.toString()
        val request = Request.Builder()
            .url("$serverUrl/api/circles/join")
            .addHeader("Authorization", "Bearer $userToken")
            .addHeader("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {
                activity?.runOnUiThread {
                    if (response.isSuccessful) {
                        AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                            .setTitle("Joined")
                            .setMessage("You've joined the circle successfully.")
                            .setPositiveButton("OK", null)
                            .show()
                    } else {
                        AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                            .setTitle("Error")
                            .setMessage("Invalid invite code.")
                            .setPositiveButton("OK", null)
                            .show()
                    }
                }
            }
        })
    }

    private fun requestBatteryOptimization() {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${requireContext().packageName}")
            }
            startActivity(intent)
        } catch (_: Exception) {
            AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
                .setTitle("Battery Settings")
                .setMessage("Please disable battery optimization for Magneetar manually.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun openDashboard() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://app.magneetar.me/login")))
        } catch (_: Exception) {}
    }

    private fun confirmLogout() {
        AlertDialog.Builder(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_MaterialAlertDialog)
            .setTitle("Sign Out")
            .setMessage("Background protection will stop. Are you sure?")
            .setPositiveButton("Sign Out") { _, _ -> doLogout() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun doLogout() {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        prefs.edit().clear().apply()
        TokenVault.clear(requireContext())

        val intent = Intent(requireContext(), MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }
}
