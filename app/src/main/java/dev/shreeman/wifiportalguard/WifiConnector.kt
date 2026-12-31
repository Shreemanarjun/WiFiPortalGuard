package dev.shreeman.wifiportalguard

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build

/** Wrapper around ConnectivityManager and Wi-Fi network suggestions. */
object WifiConnector {

    /** Returned when the suggestion API refused the request before reaching the framework. */
    const val STATUS_BAD_PASSWORD = -1
    const val STATUS_SECURITY_EXCEPTION = -2

    fun isWifiConnected(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun isWifiEnabled(context: Context): Boolean =
        context.getSystemService(WifiManager::class.java)?.isWifiEnabled == true

    /**
     * SSID of the active Wi-Fi network, or null when not on Wi-Fi.
     * Uses WifiManager.connectionInfo because the WifiInfo attached to
     * NetworkCapabilities hides the SSID on Wear OS even with location granted.
     */
    @Suppress("DEPRECATION")
    fun currentSsid(context: Context): String? {
        if (!isWifiConnected(context)) return null
        val wm = context.getSystemService(WifiManager::class.java) ?: return null
        return try {
            cleanSsid(wm.connectionInfo.ssid)
        } catch (e: SecurityException) {
            null
        }
    }

    /**
     * Suggests the network to the system (the only way a normal app can connect on
     * Android 10+). Returns a WifiManager.STATUS_NETWORK_SUGGESTIONS_* code.
     */
    fun connect(
        context: Context,
        ssid: String,
        security: String,
        password: String,
        hidden: Boolean = false
    ): Int {
        val wm = context.getSystemService(WifiManager::class.java) ?: return STATUS_SECURITY_EXCEPTION
        val suggestion: WifiNetworkSuggestion = try {
            val builder = WifiNetworkSuggestion.Builder().setSsid(ssid)
            if (hidden && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setIsHiddenSsid(true)
            }
            val sae = security.contains("WPA3")
            val psk = security.contains("WPA2") || security == "WPA-Enterprise" || security == "WEP"
            when {
                security == "OWE" -> builder.setIsEnhancedOpen(true)
                sae && psk -> builder.setWpa2Passphrase(password).setWpa3Passphrase(password)
                sae -> builder.setWpa3Passphrase(password)
                psk -> builder.setWpa2Passphrase(password)
            }
            builder.build()
        } catch (e: IllegalArgumentException) {
            return STATUS_BAD_PASSWORD
        }
        return try {
            forget(context, ssid) // replace any older suggestion for this SSID (new password)
            wm.addNetworkSuggestions(listOf(suggestion))
        } catch (e: SecurityException) {
            STATUS_SECURITY_EXCEPTION
        }
    }

    /** Removes app suggestions for this SSID. Saved system networks are left alone. */
    fun forget(context: Context, ssid: String) {
        val wm = context.getSystemService(WifiManager::class.java) ?: return
        val current: List<WifiNetworkSuggestion> = try {
            wm.getNetworkSuggestions() ?: emptyList()
        } catch (e: SecurityException) {
            return
        }
        val toRemove = current.filter { it.ssid == ssid }
        if (toRemove.isNotEmpty()) {
            try {
                wm.removeNetworkSuggestions(toRemove)
            } catch (e: SecurityException) {
                // nothing we can do without the permission
            }
        }
    }

    /** SSIDs currently suggested (saved) by this app. */
    fun savedSsids(context: Context): List<String> {
        val wm = context.getSystemService(WifiManager::class.java) ?: return emptyList()
        val current: List<WifiNetworkSuggestion> = try {
            wm.getNetworkSuggestions() ?: emptyList()
        } catch (e: SecurityException) {
            return emptyList()
        }
        return current.mapNotNull { it.ssid }.distinct().sorted()
    }
}

/** Strips the quotes Android adds around SSIDs and maps placeholder values to null. */
internal fun cleanSsid(raw: String?): String? {
    if (raw.isNullOrEmpty() || (raw.startsWith("<") && raw.endsWith(">"))) return null
    return if (raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")) {
        raw.substring(1, raw.length - 1)
    } else {
        raw
    }
}
