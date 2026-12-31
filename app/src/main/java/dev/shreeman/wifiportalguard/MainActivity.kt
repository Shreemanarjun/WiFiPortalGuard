package dev.shreeman.wifiportalguard

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Main screen: connection status, portal guard, saved networks and the nearby Wi-Fi list. */
class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())

    private lateinit var listView: ListView
    private lateinit var adapter: NetworksAdapter
    private lateinit var statusTitle: TextView
    private lateinit var statusSsid: TextView
    private lateinit var statusDetail: TextView
    private lateinit var guardButton: TextView
    private lateinit var scanStatus: TextView
    private lateinit var clock: TextView

    private lateinit var connectivityManager: ConnectivityManager
    private var wifiManager: WifiManager? = null

    private var connectedSsid: String? = null
    private var wifiConnected = false
    private var verification: ConnectivityVerifier.Result? = null
    private var verifiedSsid: String? = null
    private var verifying = false
    private var resumed = false
    private var askedPermissions = false
    private var scanReceiverRegistered = false
    private var networkCallbackRegistered = false
    private var lastScanRequest = 0L

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = postConnectivityChanged()
        override fun onLost(network: Network) = postConnectivityChanged()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
            postConnectivityChanged()
    }

    private fun postConnectivityChanged() {
        handler.post { onConnectivityChanged() }
    }

    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = loadScanResults()
    }

    private val scanTimeout = Runnable { loadScanResults() }

    private val clockTick = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        wifiManager = getSystemService(WifiManager::class.java)

        listView = findViewById(R.id.network_list)
        val header = layoutInflater.inflate(R.layout.header_status, listView, false)
        listView.addHeaderView(header, null, false)
        val footer = layoutInflater.inflate(R.layout.footer_hidden, listView, false)
        listView.addFooterView(footer, null, true)

        statusTitle = header.findViewById(R.id.status_title)
        statusSsid = header.findViewById(R.id.status_ssid)
        statusDetail = header.findViewById(R.id.status_detail)
        guardButton = header.findViewById(R.id.btn_guard)
        scanStatus = header.findViewById(R.id.scan_status)
        clock = header.findViewById(R.id.clock)

        adapter = NetworksAdapter()
        listView.adapter = adapter
        listView.onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ ->
            if (position == 0) return@OnItemClickListener
            val index = position - 1
            if (index < adapter.count) {
                val network = adapter.getItem(index)
                startActivity(
                    Intent(this, ConnectActivity::class.java)
                        .putExtra(ConnectActivity.EXTRA_SSID, network.ssid)
                        .putExtra(ConnectActivity.EXTRA_SECURITY, network.security)
                )
            } else {
                startActivity(
                    Intent(this, ConnectActivity::class.java)
                        .putExtra(ConnectActivity.EXTRA_MANUAL, true)
                )
            }
        }

        header.findViewById<View>(R.id.btn_scan).setOnClickListener { requestScan(true) }
        header.findViewById<View>(R.id.btn_verify).setOnClickListener { verifyNow() }
        header.findViewById<View>(R.id.btn_saved).setOnClickListener {
            startActivity(Intent(this, SavedNetworksActivity::class.java))
        }
        guardButton.setOnClickListener {
            val changed = Fixer.apply(this)
            Scheduler.schedule(this)
            if (!Fixer.hasPermission(this)) {
                toast(R.string.guard_needs_adb, Toast.LENGTH_LONG)
            } else if (changed) {
                toast(R.string.guard_on_toast, Toast.LENGTH_SHORT)
            }
            refreshStatus()
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        Fixer.start(this)
        handler.removeCallbacks(clockTick)
        handler.post(clockTick)
        if (needsPermission()) {
            ensurePermissions()
        }
        attachListeners()
        requestScan(false)
        refreshStatus()
        if (wifiConnected) {
            verifyNow()
        }
        TileRefresh.refresh(this)
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        handler.removeCallbacks(clockTick)
        handler.removeCallbacks(scanTimeout)
        if (scanReceiverRegistered) {
            unregisterReceiver(scanReceiver)
            scanReceiverRegistered = false
        }
        if (networkCallbackRegistered) {
            connectivityManager.unregisterNetworkCallback(networkCallback)
            networkCallbackRegistered = false
        }
    }

    private fun hasScanPermission(): Boolean =
        checkSelfPermission("android.permission.NEARBY_WIFI_DEVICES") ==
            PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasLocationPermission(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasNotificationPermission(): Boolean =
        checkSelfPermission("android.permission.POST_NOTIFICATIONS") ==
            PackageManager.PERMISSION_GRANTED

    private fun needsPermission(): Boolean =
        !hasScanPermission() || !hasLocationPermission() ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission())

    private fun ensurePermissions() {
        if (askedPermissions) return
        askedPermissions = true
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                "android.permission.NEARBY_WIFI_DEVICES",
                Manifest.permission.ACCESS_FINE_LOCATION,
                "android.permission.POST_NOTIFICATIONS"
            )
        } else {
            arrayOf(
                "android.permission.NEARBY_WIFI_DEVICES",
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
        requestPermissions(permissions, REQ_PERMISSIONS)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERMISSIONS) return
        askedPermissions = false
        if (!resumed) return
        attachListeners()
        requestScan(true)
        refreshStatus()
        if (wifiConnected) {
            verifyNow()
        }
    }

    private fun attachListeners() {
        if (!hasScanPermission()) return
        if (!scanReceiverRegistered) {
            registerReceiver(scanReceiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION))
            scanReceiverRegistered = true
        }
        if (!networkCallbackRegistered) {
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            connectivityManager.registerNetworkCallback(request, networkCallback)
            networkCallbackRegistered = true
        }
    }

    private fun requestScan(force: Boolean) {
        if (!hasScanPermission()) {
            scanStatus.setText(R.string.perm_needed)
            return
        }
        if (wifiManager == null || !WifiConnector.isWifiEnabled(this)) {
            adapter.setData(emptyList())
            scanStatus.setText(R.string.wifi_off_hint)
            return
        }
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastScanRequest < 2500L) return
        lastScanRequest = now
        val started = wifiManager?.startScan() == true
        scanStatus.setText(R.string.scanning)
        handler.removeCallbacks(scanTimeout)
        handler.postDelayed(scanTimeout, if (started) 1500L else 350L)
    }

    private fun loadScanResults() {
        if (!resumed || !hasScanPermission()) return
        val results: List<ScanResult> = try {
            wifiManager?.scanResults.orEmpty()
        } catch (e: SecurityException) {
            scanStatus.setText(R.string.perm_needed)
            return
        }
        val networks = WifiScanner.toNetworks(results)
        adapter.setData(networks)
        scanStatus.text = if (networks.isEmpty()) getString(R.string.no_networks) else ""
        refreshStatus()
    }

    private fun refreshStatus() {
        connectedSsid = WifiConnector.currentSsid(this)
        wifiConnected = WifiConnector.isWifiConnected(this)
        val wifiOn = WifiConnector.isWifiEnabled(this)

        if (wifiConnected) {
            statusTitle.setText(R.string.status_connected)
            statusTitle.setTextColor(COLOR_ACCENT)
            statusSsid.text = connectedSsid ?: getString(R.string.unknown_network)
        } else if (!wifiOn) {
            statusTitle.setText(R.string.status_wifi_off)
            statusTitle.setTextColor(COLOR_IDLE)
            statusSsid.text = ""
        } else {
            statusTitle.setText(R.string.status_not_connected)
            statusTitle.setTextColor(COLOR_IDLE)
            statusSsid.text = ""
        }

        val verifyKey = connectedSsid ?: ""
        if (wifiConnected) {
            val result = verification
            if (verifying) {
                statusDetail.setText(R.string.status_checking)
                statusDetail.setTextColor(COLOR_IDLE)
            } else if (result != null && verifyKey == verifiedSsid) {
                when (result.state) {
                    ConnectivityVerifier.STATE_OK -> {
                        statusDetail.setText(R.string.status_internet_ok)
                        statusDetail.setTextColor(COLOR_ACCENT)
                    }
                    ConnectivityVerifier.STATE_PORTAL -> {
                        statusDetail.setText(R.string.status_sign_in)
                        statusDetail.setTextColor(COLOR_WARNING)
                    }
                    else -> {
                        statusDetail.setText(R.string.status_no_internet)
                        statusDetail.setTextColor(COLOR_WARNING)
                    }
                }
            } else {
                statusDetail.setText(R.string.status_tap_verify)
                statusDetail.setTextColor(COLOR_IDLE)
            }
        } else {
            statusDetail.setText(R.string.status_tap_to_connect)
            statusDetail.setTextColor(COLOR_IDLE)
        }

        val guardOn = Fixer.hasPermission(this) && Fixer.portalMode(this) == 0
        guardButton.setText(if (guardOn) R.string.btn_guard_on else R.string.btn_guard_off)
        guardButton.setTextColor(if (guardOn) COLOR_ACCENT else COLOR_WARNING)

        adapter.setConnected(connectedSsid)
    }

    private fun onConnectivityChanged() {
        if (!resumed) return
        val previous = connectedSsid
        val wasConnected = wifiConnected
        refreshStatus()
        if (!wifiConnected) {
            verification = null
            verifiedSsid = null
            verifying = false
        } else if (!wasConnected || verification == null || (connectedSsid ?: "") != (previous ?: "")) {
            verifyNow()
        }
        requestScan(false)
    }

    private fun verifyNow() {
        if (!wifiConnected || verifying) {
            refreshStatus()
            return
        }
        verifying = true
        val ssidAtStart = connectedSsid ?: ""
        refreshStatus()
        Thread {
            val result = ConnectivityVerifier.verify()
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                verifying = false
                verification = result
                verifiedSsid = ssidAtStart
                Fixer.storeVerification(this, result.state, ssidAtStart)
                Notifier.update(this, result.state, ssidAtStart)
                TileRefresh.refresh(this)
                refreshStatus()
            }
        }.start()
    }

    private fun updateClock() {
        clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    private fun toast(resId: Int, length: Int) {
        Toast.makeText(this, resId, length).show()
    }

    private inner class NetworksAdapter : BaseAdapter() {
        private var items: List<WifiScanner.Network> = emptyList()
        private var connected: String? = null

        fun setData(networks: List<WifiScanner.Network>) {
            items = networks
            notifyDataSetChanged()
        }

        fun setConnected(ssid: String?) {
            if (connected == ssid) return
            connected = ssid
            notifyDataSetChanged()
        }

        override fun getCount(): Int = items.size
        override fun getItem(position: Int): WifiScanner.Network = items[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(parent.context)
                .inflate(R.layout.item_network, parent, false)
            val network = getItem(position)
            val isConnected = network.ssid == connected

            view.findViewById<SignalView>(R.id.net_signal).setLevel(network.level)
            val ssidView = view.findViewById<TextView>(R.id.net_ssid)
            val metaView = view.findViewById<TextView>(R.id.net_meta)
            val lockView = view.findViewById<ImageView>(R.id.net_lock)

            ssidView.text = network.ssid
            ssidView.setTextColor(if (isConnected) COLOR_ACCENT else COLOR_WHITE)
            metaView.text = if (isConnected) {
                getString(R.string.network_meta_connected, network.security)
            } else {
                network.security
            }
            metaView.setTextColor(if (isConnected) COLOR_ACCENT else COLOR_IDLE)
            lockView.visibility = if (network.secured) View.VISIBLE else View.INVISIBLE
            return view
        }
    }

    companion object {
        private const val REQ_PERMISSIONS = 1
        private const val COLOR_ACCENT = 0xFF7CE0A3.toInt()
        private const val COLOR_WARNING = 0xFFFFC46B.toInt()
        private const val COLOR_IDLE = 0xFF94A39B.toInt()
        private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
    }
}
