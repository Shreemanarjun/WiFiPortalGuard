package dev.shreeman.wifiportalguard

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.method.PasswordTransformationMethod
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Connect to one network: password -> system suggestion -> connected -> verify internet. */
class ConnectActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())

    private var ssid: String = ""
    private var security: String = "WPA2"
    private var manual = false
    private var hidden = false
    private var secured = true

    private lateinit var ssidView: TextView
    private lateinit var ssidInput: EditText
    private lateinit var metaView: TextView
    private lateinit var statusView: TextView
    private lateinit var portalView: TextView
    private lateinit var signInButton: TextView
    private lateinit var passwordView: EditText
    private lateinit var showToggle: TextView
    private lateinit var primaryButton: TextView
    private lateinit var connectedActions: LinearLayout

    private var showingPassword = false
    private var connecting = false
    private var connectedState = false
    private var verifying = false
    private var destroyed = false
    private var connectStartedAt = 0L
    private var slowHintShown = false
    private var portalUrl: String? = null
    private var supplicantRegistered = false

    private val pollTask = object : Runnable {
        override fun run() {
            if (destroyed || !connecting) return
            if (ssid == WifiConnector.currentSsid(this@ConnectActivity)) {
                connecting = false
                enterConnectedState()
                return
            }
            val elapsed = SystemClock.uptimeMillis() - connectStartedAt
            if (elapsed > CONNECT_TIMEOUT_MS) {
                connecting = false
                showInputState(getString(R.string.connect_timeout), COLOR_WARNING)
                return
            }
            if (elapsed > SLOW_SCAN_HINT_MS && !slowHintShown) {
                slowHintShown = true
                setStatus(getString(R.string.connecting_wait), COLOR_ACCENT)
            }
            handler.postDelayed(this, POLL_INTERVAL_MS)
        }
    }

    private val supplicantReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!connecting) return
            val error = intent?.getIntExtra(WifiManager.EXTRA_SUPPLICANT_ERROR, -1) ?: -1
            if (error == WifiManager.ERROR_AUTHENTICATING) {
                connecting = false
                handler.removeCallbacks(pollTask)
                WifiConnector.forget(this@ConnectActivity, ssid)
                showInputState(getString(R.string.wrong_password), COLOR_DANGER)
            }
        }
    }

    private val forgetTask = Runnable {
        if (destroyed) return@Runnable
        if (ssid == WifiConnector.currentSsid(this)) {
            setStatus(getString(R.string.saved_network_stays), COLOR_WARNING)
            portalView.visibility = View.GONE
            signInButton.visibility = View.GONE
        } else {
            showInputState(getString(R.string.forgotten), COLOR_IDLE)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manual = intent.getBooleanExtra(EXTRA_MANUAL, false)
        val extraSsid = intent.getStringExtra(EXTRA_SSID)
        val extraSecurity = intent.getStringExtra(EXTRA_SECURITY)
        if (!manual && extraSsid == null) {
            finish()
            return
        }
        ssid = if (manual) "" else extraSsid!!
        security = if (manual) "WPA2" else (extraSecurity ?: "WPA2")
        hidden = manual
        secured = security != "Open" && security != "OWE"

        setContentView(R.layout.activity_connect)
        ssidView = findViewById(R.id.conn_ssid)
        ssidInput = findViewById(R.id.conn_ssid_input)
        metaView = findViewById(R.id.conn_meta)
        statusView = findViewById(R.id.conn_status)
        portalView = findViewById(R.id.conn_portal)
        signInButton = findViewById(R.id.conn_signin)
        passwordView = findViewById(R.id.conn_password)
        showToggle = findViewById(R.id.conn_show)
        primaryButton = findViewById(R.id.conn_primary)
        connectedActions = findViewById(R.id.conn_secondary_row)

        if (manual) {
            ssidView.setText(R.string.manual_title)
            ssidInput.visibility = View.VISIBLE
            metaView.setText(R.string.manual_meta)
        } else {
            ssidView.text = ssid
            metaView.text = getString(
                if (secured) R.string.conn_meta_secured else R.string.conn_meta_open, security
            )
        }

        showToggle.setOnClickListener { togglePasswordVisibility() }
        primaryButton.setOnClickListener { onPrimaryClicked() }
        signInButton.setOnClickListener { openPortalOnPhone() }
        findViewById<View>(R.id.conn_verify).setOnClickListener { verify() }
        findViewById<View>(R.id.conn_forget).setOnClickListener { forget() }
        passwordView.setOnEditorActionListener { v, actionId, event ->
            val enter = event != null && event.keyCode == KeyEvent.KEYCODE_ENTER &&
                event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_SEND || enter
            ) {
                onPrimaryClicked()
                true
            } else {
                false
            }
        }

        if (!manual && ssid == WifiConnector.currentSsid(this)) {
            enterConnectedState()
        } else {
            showInputState(getString(inputHint()), COLOR_IDLE)
        }
    }

    override fun onStart() {
        super.onStart()
        if (!supplicantRegistered) {
            registerReceiver(supplicantReceiver, IntentFilter(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION))
            supplicantRegistered = true
        }
    }

    override fun onStop() {
        super.onStop()
        if (supplicantRegistered) {
            unregisterReceiver(supplicantReceiver)
            supplicantRegistered = false
        }
    }

    override fun onDestroy() {
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMISSIONS && !connectedState && !connecting) {
            setStatus(
                getString(if (hasPermission()) R.string.perm_granted else R.string.permission_missing),
                if (hasPermission()) COLOR_IDLE else COLOR_WARNING
            )
        }
    }

    private fun inputHint(): Int =
        if (manual) R.string.enter_hidden_details
        else if (secured) R.string.enter_password
        else R.string.open_network_hint

    private fun hasPermission(): Boolean =
        checkSelfPermission("android.permission.NEARBY_WIFI_DEVICES") == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun onPrimaryClicked() {
        if (connecting) {
            cancelConnect()
            return
        }
        if (connectedState) {
            finish()
            return
        }
        if (manual) {
            val typed = ssidInput.text.toString().trim()
            if (typed.isEmpty()) {
                setStatus(getString(R.string.enter_ssid_first), COLOR_DANGER)
                return
            }
            ssid = typed
        }
        if (!WifiScanner.isSupported(security)) {
            setStatus(getString(R.string.unsupported_security), COLOR_DANGER)
            return
        }
        if (!hasPermission()) {
            requestPermissions(
                arrayOf("android.permission.NEARBY_WIFI_DEVICES", Manifest.permission.ACCESS_FINE_LOCATION),
                REQ_PERMISSIONS
            )
            setStatus(getString(R.string.permission_missing), COLOR_WARNING)
            return
        }
        val password = passwordView.text.toString()
        if (secured && (password.length < 8 || password.length > 63)) {
            setStatus(getString(R.string.password_too_short), COLOR_DANGER)
            return
        }
        if (!WifiConnector.isWifiEnabled(this)) {
            setStatus(getString(R.string.wifi_off), COLOR_DANGER)
            return
        }
        hideKeyboard()
        startConnect(password)
    }

    private fun startConnect(password: String) {
        when (val status = WifiConnector.connect(this, ssid, security, password, hidden)) {
            WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS -> enterConnectingState()
            WifiConnector.STATUS_SECURITY_EXCEPTION ->
                setStatus(getString(R.string.permission_missing), COLOR_WARNING)
            WifiConnector.STATUS_BAD_PASSWORD ->
                setStatus(getString(R.string.password_too_short), COLOR_DANGER)
            WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED ->
                setStatus(getString(R.string.suggestion_disallowed), COLOR_DANGER)
            else -> setStatus(getString(R.string.suggestion_add_failed, status), COLOR_DANGER)
        }
    }

    private fun enterConnectingState() {
        connecting = true
        connectedState = false
        verifying = false
        slowHintShown = false
        connectStartedAt = SystemClock.uptimeMillis()
        passwordView.visibility = View.GONE
        showToggle.visibility = View.GONE
        connectedActions.visibility = View.GONE
        portalView.visibility = View.GONE
        signInButton.visibility = View.GONE
        primaryButton.setText(R.string.btn_cancel)
        setStatus(getString(R.string.connecting_full), COLOR_ACCENT)
        handler.removeCallbacks(pollTask)
        handler.postDelayed(pollTask, POLL_INTERVAL_MS)
    }

    private fun cancelConnect() {
        handler.removeCallbacks(pollTask)
        connecting = false
        WifiConnector.forget(this, ssid)
        showInputState(getString(inputHint()), COLOR_IDLE)
    }

    private fun enterConnectedState() {
        connecting = false
        connectedState = true
        passwordView.visibility = View.GONE
        showToggle.visibility = View.GONE
        connectedActions.visibility = View.VISIBLE
        primaryButton.setText(R.string.btn_done)
        portalView.visibility = View.GONE
        signInButton.visibility = View.GONE
        verify()
    }

    private fun verify() {
        if (verifying) return
        verifying = true
        setStatus(getString(R.string.connected_checking), COLOR_ACCENT)
        portalView.visibility = View.GONE
        signInButton.visibility = View.GONE
        Thread {
            val result = ConnectivityVerifier.verify()
            runOnUiThread {
                if (destroyed) return@runOnUiThread
                verifying = false
                renderVerification(result)
            }
        }.start()
    }

    private fun renderVerification(result: ConnectivityVerifier.Result) {
        if (ssid != WifiConnector.currentSsid(this)) {
            showInputState(getString(R.string.not_connected_now), COLOR_WARNING)
            return
        }
        Fixer.storeVerification(this, result.state, ssid)
        Notifier.update(this, result.state, ssid)
        TileRefresh.refresh(this)
        portalUrl = null
        signInButton.visibility = View.GONE
        when (result.state) {
            ConnectivityVerifier.STATE_OK -> {
                setStatus(getString(R.string.connected_ok), COLOR_ACCENT)
                portalView.visibility = View.GONE
            }
            ConnectivityVerifier.STATE_PORTAL -> {
                setStatus(getString(R.string.connected_portal), COLOR_WARNING)
                portalUrl = result.portalUrl
                portalView.text = getString(R.string.portal_hint, shorten(result.portalUrl))
                portalView.visibility = View.VISIBLE
                signInButton.visibility = View.VISIBLE
            }
            else -> {
                setStatus(getString(R.string.connected_no_internet), COLOR_WARNING)
                portalView.visibility = View.GONE
            }
        }
    }

    private fun openPortalOnPhone() {
        val url = portalUrl ?: return
        setStatus(getString(R.string.opening_on_phone), COLOR_IDLE)
        RemotePortal.openOnPhone(this, url) { ok ->
            if (isFinishing || isDestroyed) return@openOnPhone
            if (ok) {
                setStatus(getString(R.string.portal_hint_short), COLOR_WARNING)
            } else {
                setStatus(getString(R.string.connected_portal), COLOR_WARNING)
                Toast.makeText(this, R.string.phone_unreachable, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun shorten(url: String?): String {
        if (url == null) return ""
        return if (url.length > 46) url.substring(0, 46) + "…" else url
    }

    private fun forget() {
        WifiConnector.forget(this, ssid)
        handler.removeCallbacks(forgetTask)
        handler.postDelayed(forgetTask, FORGET_SETTLE_MS)
    }

    private fun showInputState(message: String, color: Int) {
        connecting = false
        connectedState = false
        verifying = false
        passwordView.visibility = if (secured) View.VISIBLE else View.GONE
        showToggle.visibility = if (secured) View.VISIBLE else View.GONE
        connectedActions.visibility = View.GONE
        primaryButton.setText(R.string.btn_connect)
        portalView.visibility = View.GONE
        signInButton.visibility = View.GONE
        setStatus(message, color)
    }

    private fun setStatus(text: String, color: Int) {
        statusView.text = text
        statusView.setTextColor(color)
    }

    private fun togglePasswordVisibility() {
        showingPassword = !showingPassword
        passwordView.transformationMethod =
            if (showingPassword) null else PasswordTransformationMethod.getInstance()
        passwordView.setSelection(passwordView.text.length)
        showToggle.setText(if (showingPassword) R.string.hide_password else R.string.show_password)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(passwordView.windowToken, 0)
        passwordView.clearFocus()
    }

    companion object {
        const val EXTRA_SSID = "ssid"
        const val EXTRA_SECURITY = "security"
        const val EXTRA_MANUAL = "manual"

        private const val REQ_PERMISSIONS = 1
        private const val COLOR_ACCENT = 0xFF7CE0A3.toInt()
        private const val COLOR_WARNING = 0xFFFFC46B.toInt()
        private const val COLOR_DANGER = 0xFFFF8A80.toInt()
        private const val COLOR_IDLE = 0xFF94A39B.toInt()
        private const val CONNECT_TIMEOUT_MS = 180_000L
        private const val POLL_INTERVAL_MS = 800L
        private const val SLOW_SCAN_HINT_MS = 8000L
        private const val FORGET_SETTLE_MS = 1500L
    }
}
