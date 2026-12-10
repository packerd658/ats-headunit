package com.andrerinas.openheadunit.rig

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import androidx.appcompat.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.andrerinas.openheadunit.App
import com.andrerinas.openheadunit.R
import com.andrerinas.openheadunit.aap.AapProjectionActivity
import com.andrerinas.openheadunit.aap.AapService
import com.andrerinas.openheadunit.connection.CommManager
import com.andrerinas.openheadunit.connection.ConnectionStage
import com.andrerinas.openheadunit.connection.ConnectionStageTracker
import com.andrerinas.openheadunit.main.MainActivity
import com.andrerinas.openheadunit.main.OnboardingActivity
import com.andrerinas.openheadunit.main.SettingsActivity
import com.andrerinas.openheadunit.utils.Settings
import com.andrerinas.openheadunit.utils.SystemUI
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

/**
 * The ATS rig's start screen. It is the home app's target, so it is what the unit shows after
 * boot and whenever Android Auto is not on screen: a clock, the connection status, and a live
 * American Truck Simulator card read from TruckNav on the PC. Connecting itself is untouched:
 * the service listens for USB and wireless as it does under the stock home screen, and the
 * projection screen opens over this one when a phone connects.
 */
class RigHomeActivity : AppCompatActivity() {

    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var mainButton: Button
    private lateinit var atsState: TextView
    private lateinit var atsMessage: TextView
    private lateinit var atsLive: View
    private lateinit var speed: TextView
    private lateinit var speedUnit: TextView
    private lateinit var gear: TextView
    private lateinit var limitSign: View
    private lateinit var limitValue: TextView
    private lateinit var fuelBar: ProgressBar
    private lateinit var fuelText: TextView
    private lateinit var jobTitle: TextView
    private lateinit var jobDetail: TextView

    private var pulse: ObjectAnimator? = null
    private var feed: TruckNavFeed? = null
    private var feedConnected = false
    private var lastTelemetryAt = 0L
    private var projecting = false
    private var stage: ConnectionStage? = null

    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = renderStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = Settings(this).screenOrientation.androidOrientation
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_rig_home)

        statusDot = findViewById(R.id.rig_status_dot)
        statusTitle = findViewById(R.id.rig_status_title)
        statusDetail = findViewById(R.id.rig_status_detail)
        mainButton = findViewById(R.id.rig_btn_main)
        atsState = findViewById(R.id.rig_ats_state)
        atsMessage = findViewById(R.id.rig_ats_message)
        atsLive = findViewById(R.id.rig_ats_live)
        speed = findViewById(R.id.rig_speed)
        speedUnit = findViewById(R.id.rig_speed_unit)
        gear = findViewById(R.id.rig_gear)
        limitSign = findViewById(R.id.rig_limit)
        limitValue = findViewById(R.id.rig_limit_value)
        fuelBar = findViewById(R.id.rig_fuel_bar)
        fuelText = findViewById(R.id.rig_fuel_text)
        jobTitle = findViewById(R.id.rig_job_title)
        jobDetail = findViewById(R.id.rig_job_detail)

        mainButton.setOnClickListener {
            if (projecting) startActivity(AapProjectionActivity.intent(this))
            else openHeadUnitMenu()
        }
        findViewById<Button>(R.id.rig_btn_headunit).setOnClickListener { openHeadUnitMenu() }
        findViewById<Button>(R.id.rig_btn_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.rig_btn_pc).setOnClickListener { askForPcAddress() }
        findViewById<View>(R.id.rig_ats_card).setOnClickListener { if (atsLive.visibility != View.VISIBLE) askForPcAddress() }

        // Keep content clear of the rounded corners and any cutout in immersive mode.
        val root = findViewById<View>(R.id.rig_root)
        val basePad = intArrayOf(root.paddingLeft, root.paddingTop, root.paddingRight, root.paddingBottom)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            v.setPadding(basePad[0] + cut.left, basePad[1] + cut.top, basePad[2] + cut.right, basePad[3] + cut.bottom)
            insets
        }

        pulse = ObjectAnimator.ofFloat(statusDot, View.ALPHA, 1f, 0.25f).apply {
            duration = 900
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }

        // Connection status from the head unit's own state.
        val comm = App.provide(this).commManager
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                comm.connectionState.combine(ConnectionStageTracker.stage) { c, s -> c to s }.collect { (c, s) ->
                    projecting = c is CommManager.ConnectionState.Connected ||
                        c is CommManager.ConnectionState.StartingTransport ||
                        c is CommManager.ConnectionState.HandshakeComplete ||
                        c is CommManager.ConnectionState.TransportStarted
                    stage = s
                    renderStatus()
                }
            }
        }
        renderAts(null)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        // Same as the stock home: make sure the service is up so USB and wireless are listened for.
        if (AapService.instance == null) {
            ContextCompat.startForegroundService(this, Intent(this, AapService::class.java))
        }
        // First run: the setup wizard (permissions, video test, connection choice) still applies.
        val settings = Settings(this)
        if (settings.onboardingVersion < OnboardingActivity.CURRENT_ONBOARDING_VERSION &&
            !OnboardingActivity.deferredThisSession) {
            startActivity(Intent(this, OnboardingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED)
        else registerReceiver(usbReceiver, filter)
        startFeed()
        renderStatus()
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(usbReceiver) } catch (_: IllegalArgumentException) { }
        feed?.stop()
        feed = null
        pulse?.cancel()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    /** This is the home screen: Back has nowhere to go. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { }

    /** Full screen the same way the projection screen does, using the head unit's own setting. */
    private fun hideSystemBars() {
        SystemUI.applySystemBars(window, Settings(this).fullscreenMode)
    }

    private fun openHeadUnitMenu() {
        startActivity(Intent(this, MainActivity::class.java))
    }

    // ------------------------------------------------------------------ connection status

    private fun usbDeviceName(): String? {
        val usb = getSystemService(Context.USB_SERVICE) as? UsbManager ?: return null
        val dev = usb.deviceList.values.firstOrNull() ?: return null
        val name = if (Build.VERSION.SDK_INT >= 21) listOfNotNull(dev.manufacturerName, dev.productName).joinToString(" ") else ""
        return name.ifBlank { "USB device" }
    }

    private fun renderStatus() {
        if (!::statusTitle.isInitialized) return
        val s = stage
        val usbName = usbDeviceName()
        when {
            projecting -> {
                setStatus(GREEN, "Android Auto is running", "Tap the button below to go back to it", pulsing = false)
                mainButton.text = "Back to Android Auto"
            }
            s != null -> {
                setStatus(AMBER, getString(s.label), usbName?.let { "Over USB: $it" } ?: "Plug your phone into the hub, or turn on the Carsifi", pulsing = true)
                mainButton.text = "Connection details"
            }
            usbName != null -> {
                setStatus(AMBER, "$usbName plugged in", "Waiting for Android Auto to start", pulsing = true)
                mainButton.text = "Connect"
            }
            else -> {
                setStatus(GREY, "Waiting for your phone", "Plug your phone into the hub, or turn on the Carsifi", pulsing = true)
                mainButton.text = "Connect"
            }
        }
    }

    private fun setStatus(color: Int, title: String, detail: String, pulsing: Boolean) {
        ViewCompat.setBackgroundTintList(statusDot, ColorStateList.valueOf(color))
        statusTitle.text = title
        statusDetail.text = detail
        if (pulsing) { if (pulse?.isStarted != true) pulse?.start() }
        else { pulse?.cancel(); statusDot.alpha = 1f }
    }

    // ------------------------------------------------------------------ ATS card

    private fun pcHost(): String = prefs.getString(KEY_HOST, "")?.trim().orEmpty()

    private fun startFeed() {
        feed?.stop()
        feed = null
        feedConnected = false
        val host = pcHost()
        if (host.isEmpty()) { renderAts(null); return }
        val port = host.substringAfterLast(':', "").toIntOrNull()
        val f = TruckNavFeed(if (port != null) host.substringBeforeLast(':') else host, port ?: TELEMETRY_PORT, object : TruckNavFeed.Listener {
            override fun onMessage(json: String) {
                val now = System.currentTimeMillis()
                if (now - lastTelemetryAt < 400) return   // a few updates a second is plenty
                lastTelemetryAt = now
                val o = try { JSONObject(json) } catch (_: Exception) { return }
                runOnUiThread { if (feed != null) renderAts(o) }
            }
            override fun onConnection(connected: Boolean, error: String?) {
                runOnUiThread {
                    feedConnected = connected
                    if (!connected) renderAts(null)
                }
            }
        })
        feed = f
        f.start()
        renderAts(null)
    }

    private fun renderAts(o: JSONObject?) {
        val host = pcHost()
        val game = o?.optString("game", "").orEmpty()
        val running = o != null && game.isNotEmpty() && !game.equals("unknown", true)
        atsLive.visibility = if (running) View.VISIBLE else View.GONE
        atsMessage.visibility = if (running) View.GONE else View.VISIBLE
        atsState.text = when {
            host.isEmpty() -> "Not set up"
            running && o!!.optBoolean("paused") -> "● Paused"
            running -> "● Live"
            feedConnected || o != null -> "TruckNav connected"
            else -> "Offline"
        }
        atsState.setTextColor(if (running) GREEN else GREY_TEXT)
        if (!running) {
            atsMessage.text = when {
                host.isEmpty() -> "Tap here or ATS PC to enter\nyour gaming PC's address"
                feedConnected || o != null -> "Start American Truck Simulator\non the PC"
                else -> "Can't reach TruckNav at $host\nIs the PC on and TruckNav running?"
            }
            return
        }
        o!!
        val dash = o.optJSONObject("truck")?.optJSONObject("current")?.optJSONObject("dashboard") ?: JSONObject()
        val consts = o.optJSONObject("truck")?.optJSONObject("constants") ?: JSONObject()
        val nav = o.optJSONObject("navigation") ?: JSONObject()
        val job = o.optJSONObject("job") ?: JSONObject()

        val mph = Math.round(Math.abs(dash.optDouble("speedMph", 0.0))).toInt()
        val limit = Math.round(nav.optDouble("speedLimitMph", 0.0)).toInt()
        speed.text = mph.toString()
        speed.setTextColor(if (limit > 0 && mph > limit + 2) RED else Color.WHITE)
        speedUnit.text = if (dash.optBoolean("cruiseControlActive"))
            "mph · cruise ${Math.round(dash.optDouble("cruiseControlSpeedMph", 0.0))}" else "mph"
        val g = dash.optInt("currentGear", 0)
        val truck = "${consts.optString("brand", "")} ${consts.optString("name", "")}".trim()
        gear.text = listOf(if (g == 0) "N" else if (g < 0) "R" else "Gear $g", truck).filter { it.isNotEmpty() }.joinToString("  ·  ")
        limitSign.visibility = if (limit > 0) View.VISIBLE else View.GONE
        limitValue.text = limit.toString()

        val fuel = dash.optDouble("fuelAmount", 0.0)
        val cap = consts.optDouble("fuelCapacity", 0.0)
        fuelBar.progress = if (cap > 0) Math.round(100 * fuel / cap).toInt() else 0
        fuelText.text = String.format(Locale.US, "%d gal · %d mi", Math.round(fuel * 0.264172), Math.round(dash.optDouble("fuelRange", 0.0) * 0.621371))
        fuelText.setTextColor(if (dash.optBoolean("fuelWarning")) AMBER else Color.WHITE)

        val cargo = job.optJSONObject("cargo")?.optString("name", "").orEmpty()
        val company = job.optString("companyDestination", "")
        val city = job.optString("cityDestination", "")
        val income = job.optLong("income", 0)
        val dest = listOf(company, city).filter { it.isNotEmpty() }.joinToString(", ")
        if (income > 0 || dest.isNotEmpty()) {
            jobTitle.text = if (cargo.isNotEmpty()) "$cargo → $dest" else dest
            val miles = nav.optDouble("distance", 0.0) / 1609.344
            val parts = mutableListOf<String>()
            if (miles > 0.1) parts += String.format(Locale.US, if (miles < 10) "%.1f mi to go" else "%.0f mi to go", miles)
            gameMinutes(job.optString("remainingDeliveryTime", ""))?.let { parts += "deliver in ${duration(it)}" }
            if (income > 0) parts += String.format(Locale.US, "$%,d", income)
            jobDetail.text = parts.joinToString("  ·  ")
        } else {
            jobTitle.text = "Free roam"
            jobDetail.text = "No job right now"
        }
    }

    private fun askForPcAddress() {
        val input = EditText(this).apply {
            setText(pcHost())
            hint = "192.168.1.50"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine()
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI or android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        val box = LinearLayout(this).apply {
            setPadding(60, 20, 60, 0)
            addView(input, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        AlertDialog.Builder(this)
            .setTitle("Gaming PC address")
            .setMessage("The PC running American Truck Simulator and TruckNav. Add :port if TruckNav's telemetry isn't on $TELEMETRY_PORT.")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putString(KEY_HOST, input.text.toString().trim()).apply()
                startFeed()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    companion object {
        private const val PREFS = "rig_home"
        private const val KEY_HOST = "ats-pc-host"
        private const val TELEMETRY_PORT = 30001
        private val AMBER = Color.parseColor("#F5A623")
        private val GREEN = Color.parseColor("#4CD964")
        private val RED = Color.parseColor("#FF5252")
        private val GREY = Color.parseColor("#6C727A")
        private val GREY_TEXT = Color.parseColor("#9AA0A8")

        /** TruckNav durations are dates counted from 0001-01-01, e.g. "0001-01-02T03:30:00Z". */
        fun gameMinutes(s: String): Long? {
            if (!s.startsWith("0001-01-") || s.length < 16) return null
            return try {
                val total = (s.substring(8, 10).toLong() - 1) * 1440 + s.substring(11, 13).toLong() * 60 + s.substring(14, 16).toLong()
                total.takeIf { it > 0 }
            } catch (_: NumberFormatException) { null }
        }

        fun duration(min: Long): String {
            val d = min / 1440; val h = (min % 1440) / 60; val m = min % 60
            return when { d > 0 -> "${d}d ${h}h"; h > 0 -> "${h}h ${m}m"; else -> "${m}m" }
        }
    }
}
