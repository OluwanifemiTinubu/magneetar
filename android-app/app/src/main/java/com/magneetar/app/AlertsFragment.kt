package com.magneetar.app

import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Activity tab — one timeline of what happened to the phone.
 *
 * It reads /api/dashboard/activity, which merges three things the owner cares
 * about: alerts (SOS, SIM change, phone offline), the commands the owner sent
 * and their result, and the photos and audio the phone uploaded. Before this,
 * the tab showed alerts only — a healthy account has almost none, so it read
 * "No alerts yet" and said nothing.
 *
 * Each card has a plain title ("SIM card changed", "Lock the phone — done"),
 * a detail line (why a command failed, what an alert said), the device name
 * and the local time. Cards are grouped under Today / Yesterday / a date.
 */
class AlertsFragment : Fragment() {

    private lateinit var layoutAlertList: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var tvCriticalCount: TextView

    private var chipAll: TextView? = null
    private var chipSecurity: TextView? = null
    private var chipCaptures: TextView? = null
    private var filter = FILTER_ALL
    private var cachedEvents: JSONArray? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            loadActivity()
            refreshHandler.postDelayed(this, 15_000L)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? {
        return inflater.inflate(R.layout.fragment_alerts, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        layoutAlertList = view.findViewById(R.id.layout_alert_list)
        tvEmpty = view.findViewById(R.id.tv_empty)
        tvCriticalCount = view.findViewById(R.id.tv_critical_count)
        chipAll = view.findViewById(R.id.chip_all)
        chipSecurity = view.findViewById(R.id.chip_security)
        chipCaptures = view.findViewById(R.id.chip_captures)

        chipAll?.setOnClickListener { setFilter(FILTER_ALL) }
        chipSecurity?.setOnClickListener { setFilter(FILTER_SECURITY) }
        chipCaptures?.setOnClickListener { setFilter(FILTER_CAPTURE) }

        loadActivity()
        refreshHandler.postDelayed(refreshRunnable, 15_000L)
    }

    override fun onResume() {
        super.onResume()
        loadActivity()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        refreshHandler.removeCallbacks(refreshRunnable)
    }

    private fun setFilter(newFilter: String) {
        filter = newFilter
        render()
    }

    private fun loadActivity() {
        val prefs = requireContext().getSharedPreferences("mt", 0)
        val serverUrl = prefs.getString("server_url", "") ?: ""
        val userToken = TokenVault.accessToken(requireContext())
        if (serverUrl.isEmpty() || userToken.isEmpty()) {
            tvEmpty.text = "Sign in to see activity"
            tvEmpty.visibility = View.VISIBLE
            return
        }

        val request = Request.Builder()
            .url("$serverUrl/api/dashboard/activity?limit=100")
            .addHeader("Authorization", "Bearer $userToken")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                // Never leave a blank tab: say why the list is empty.
                activity?.runOnUiThread {
                    if (cachedEvents == null) {
                        tvEmpty.text = "Could not load activity. Check your connection."
                        tvEmpty.visibility = View.VISIBLE
                    }
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body?.string() ?: return
                activity?.runOnUiThread {
                    try {
                        val arr = JSONObject(body).optJSONArray("activity") ?: return@runOnUiThread
                        cachedEvents = arr
                        render()
                    } catch (_: Exception) { }
                }
            }
        })
    }

    /** Re-render from the cached payload honoring the active filter. */
    private fun render() {
        val arr = cachedEvents ?: return
        val all = (0 until arr.length()).map { arr.getJSONObject(it) }
        val visible = all.filter { passesFilter(it) }

        layoutAlertList.removeAllViews()

        if (visible.isEmpty()) {
            tvEmpty.text = if (all.isEmpty()) "Nothing has happened yet" else "Nothing in this filter"
            tvEmpty.visibility = View.VISIBLE
            layoutAlertList.visibility = View.GONE
        } else {
            tvEmpty.visibility = View.GONE
            layoutAlertList.visibility = View.VISIBLE
        }

        var dayHeading = ""
        visible.forEach { event ->
            val whenAt = parseUtc(event.optString("at", ""))
            val day = dayLabel(whenAt)
            if (day != dayHeading) {
                layoutAlertList.addView(dayHeader(day))
                dayHeading = day
            }
            layoutAlertList.addView(createCard(event, whenAt))
            val spacer = View(requireContext())
            spacer.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 8
            )
            layoutAlertList.addView(spacer)
        }

        val critical = visible.count { isCriticalAlert(it) }
        if (critical > 0) {
            tvCriticalCount.text = if (critical == 1) "1 urgent" else "$critical urgent"
            tvCriticalCount.visibility = View.VISIBLE
        } else {
            tvCriticalCount.visibility = View.GONE
        }

        styleChip(chipAll, filter == FILTER_ALL)
        styleChip(chipSecurity, filter == FILTER_SECURITY)
        styleChip(chipCaptures, filter == FILTER_CAPTURE)
    }

    private fun styleChip(chip: TextView?, active: Boolean) {
        chip?.setBackgroundResource(if (active) R.drawable.filter_active else R.drawable.filter_inactive)
        chip?.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                // Active chips sit on the wine fill, so their label must be
                // white; inactive chips sit on the paper field.
                if (active) R.color.md_theme_onPrimary else R.color.text_secondary
            )
        )
    }

    // ── Filtering ───────────────────────────────────────────────────────────

    private fun passesFilter(event: JSONObject): Boolean {
        val kind = event.optString("kind", "")
        val name = event.optString("event", "")
        return when (filter) {
            FILTER_SECURITY -> kind == "alert" || name in SECURITY_COMMANDS
            FILTER_CAPTURE -> kind == "capture" || name.startsWith("capture_")
            else -> true
        }
    }

    /** SOS, duress and theft checks are the events that need a reaction. */
    private fun isCriticalAlert(event: JSONObject): Boolean =
        event.optString("kind", "") == "alert" && event.optString("event", "") in CRITICAL_ALERTS

    // ── Cards ───────────────────────────────────────────────────────────────

    private fun createCard(event: JSONObject, whenAt: Date?): View {
        val view = LayoutInflater.from(requireContext())
            .inflate(R.layout.item_alert_card, layoutAlertList, false)

        val kind = event.optString("kind", "")
        val name = event.optString("event", "")
        val message = event.optString("message", "").trim()
        val status = event.optString("status", "")
        // A JSON null arrives as the string "null" through optString, which
        // used to print "null · 08:52" under every row.
        val device = listOf("device_alias", "device_id")
            .map { event.optString(it, "").trim() }
            .firstOrNull { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            ?: "This phone"

        view.findViewById<TextView>(R.id.tv_alert_title).text = titleFor(kind, name)

        val detail = detailFor(kind, status, message)
        val detailView = view.findViewById<TextView>(R.id.tv_alert_message)
        if (detail.isBlank()) {
            detailView.visibility = View.GONE
        } else {
            detailView.text = detail
            detailView.visibility = View.VISIBLE
        }

        val time = if (whenAt == null) "" else SimpleDateFormat("HH:mm", Locale.getDefault()).format(whenAt)
        view.findViewById<TextView>(R.id.tv_alert_time).text =
            listOf(device, time).filter { it.isNotBlank() }.joinToString(" · ")

        val badge = view.findViewById<TextView>(R.id.tv_alert_type)
        val stripe = view.findViewById<View>(R.id.alert_stripe)
        val colorRes = when {
            isCriticalAlert(event) -> R.color.alert_critical
            kind == "alert" -> R.color.alert_warning
            else -> R.color.accent_aubergine
        }
        badge.text = badgeFor(kind, name)
        badge.setTextColor(ContextCompat.getColor(requireContext(), colorRes))
        stripe.setBackgroundColor(ContextCompat.getColor(requireContext(), colorRes))
        badge.setBackgroundResource(
            when {
                isCriticalAlert(event) -> R.drawable.badge_critical
                kind == "alert" -> R.drawable.badge_alert
                else -> R.drawable.badge_info
            }
        )

        return view
    }

    private fun dayHeader(label: String): View {
        val header = TextView(requireContext())
        header.text = label
        header.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
        header.textSize = 12f
        header.typeface = Typeface.DEFAULT_BOLD
        header.setPadding(4, 12, 4, 6)
        return header
    }

    /** Plain words for what happened — no command codes on the screen. */
    private fun titleFor(kind: String, name: String): String = when (kind) {
        "alert" -> when (name) {
            "sos" -> "SOS button pressed"
            "duress" -> "Duress code entered"
            "theft_detected" -> "Theft check triggered"
            "sim_changed", "sim_change" -> "SIM card changed"
            "geofence_exit" -> "Left a saved place"
            "geofence_enter" -> "Entered a saved place"
            "device_offline" -> "Phone went offline"
            "device_online" -> "Phone came back online"
            "failed_unlock" -> "Failed unlock attempts"
            "factory_reset" -> "Reset attempt detected"
            else -> pretty(name).ifBlank { "Alert" }
        }
        "command" -> when (name) {
            "ping" -> "Location check"
            "location_burst" -> "Precise location"
            "capture_photo" -> "Rear camera photo"
            "capture_photo_front" -> "Front camera photo"
            "capture_audio" -> "Audio recording"
            "lock" -> "Lock the phone"
            "alarm", "siren" -> "Sound the siren"
            "lost_mode" -> "Lost mode"
            "wipe" -> "Factory reset"
            else -> pretty(name).ifBlank { "Command" }
        }
        "capture" -> when (name) {
            "photo" -> "Photo sent by the phone"
            "audio" -> "Audio sent by the phone"
            else -> "File sent by the phone"
        }
        else -> pretty(name).ifBlank { "Activity" }
    }

    /** Second line: the alert text, or the honest result of the command. */
    private fun detailFor(kind: String, status: String, message: String): String {
        if (kind == "command") {
            return when (status) {
                "executed" -> "Done"
                "failed" -> message.ifBlank { "Did not work" }
                "pending" -> "Sent — waiting for the phone"
                "expired" -> "Not done — the phone did not answer"
                else -> message.ifBlank { "Sent" }
            }
        }
        return message.removePrefix("MAGNEETAR:").trim()
    }

    private fun badgeFor(kind: String, name: String): String = when (kind) {
        "alert" -> "ALERT"
        "command" -> "COMMAND"
        "capture" -> if (name == "audio") "AUDIO" else "PHOTO"
        else -> "EVENT"
    }

    private fun pretty(name: String): String =
        name.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }

    // ── Time ────────────────────────────────────────────────────────────────

    /** The feed sends fixed-width UTC stamps ("2026-12-26T04:00:36.903Z"). */
    private fun parseUtc(iso: String): Date? {
        if (iso.isBlank()) return null
        for (pattern in DATE_PATTERNS) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = TimeZone.getTimeZone("UTC")
                return format.parse(iso)
            } catch (_: Exception) {
                // try the next shape
            }
        }
        return null
    }

    private fun dayLabel(whenAt: Date?): String {
        if (whenAt == null) return "Earlier"
        val day = Calendar.getInstance().apply { time = whenAt }
        if (sameDay(day, Calendar.getInstance())) return "Today"
        if (sameDay(day, Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) })) {
            return "Yesterday"
        }
        return SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(whenAt)
    }

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    companion object {
        private const val FILTER_ALL = "all"
        private const val FILTER_SECURITY = "security"
        private const val FILTER_CAPTURE = "capture"

        private val DATE_PATTERNS = arrayOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
        )

        private val CRITICAL_ALERTS =
            setOf("sos", "duress", "theft_detected", "factory_reset")

        private val SECURITY_COMMANDS = setOf("lock", "alarm", "siren", "lost_mode", "wipe")
    }
}
