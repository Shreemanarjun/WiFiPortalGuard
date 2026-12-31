package dev.shreeman.wifiportalguard

import android.net.wifi.ScanResult

/** Turns raw scan results into a deduplicated, signal-sorted list of networks. */
object WifiScanner {

    data class Network(
        val ssid: String,
        val security: String,
        val level: Int,
        val secured: Boolean
    )

    data class Candidate(val ssid: String, val capabilities: String?, val rssi: Int)

    fun toNetworks(results: List<ScanResult>?): List<Network> =
        mergeCandidates(
            results.orEmpty()
                .filter { !it.SSID.isNullOrEmpty() }
                .map { Candidate(it.SSID, it.capabilities, it.level) }
        )

    /** Keeps the strongest BSSID per SSID, labels security and sorts by signal. */
    fun mergeCandidates(candidates: List<Candidate>): List<Network> {
        val best = LinkedHashMap<String, Candidate>()
        for (c in candidates) {
            if (c.ssid.isEmpty()) continue
            val previous = best[c.ssid]
            if (previous == null || c.rssi > previous.rssi) {
                best[c.ssid] = c
            }
        }
        return best.values
            .map { c ->
                val security = securityLabel(c.capabilities)
                Network(c.ssid, security, levelForRssi(c.rssi), security != "Open")
            }
            .sortedWith(compareByDescending<Network> { it.level }.thenBy { it.ssid.lowercase() })
    }

    /** RSSI (dBm) to 0..4 bars. */
    fun levelForRssi(rssi: Int): Int = when {
        rssi >= -55 -> 4
        rssi >= -66 -> 3
        rssi >= -77 -> 2
        rssi >= -88 -> 1
        else -> 0
    }

    fun securityLabel(capabilities: String?): String {
        val c = capabilities ?: ""
        val sae = c.contains("SAE")
        val psk = c.contains("PSK")
        val owe = c.contains("OWE")
        val wep = c.contains("WEP")
        val eap = c.contains("EAP")
        return when {
            sae && psk -> "WPA2/WPA3"
            sae -> "WPA3"
            owe -> "OWE"
            eap -> "WPA-Enterprise"
            wep -> "WEP"
            psk -> "WPA2"
            else -> "Open"
        }
    }

    /** True for security types [WifiConnector.connect] can handle. */
    fun isSupported(security: String): Boolean =
        security != "WEP" && security != "WPA-Enterprise"
}
