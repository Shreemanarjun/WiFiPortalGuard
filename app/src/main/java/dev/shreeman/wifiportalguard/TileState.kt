package dev.shreeman.wifiportalguard

/** Pure logic deciding what the Wear OS tile shows. */
object TileState {

    enum class Phase { WIFI_OFF, NOT_CONNECTED, INTERNET_OK, SIGN_IN, NO_INTERNET, CONNECTED }

    fun phase(
        wifiConnected: Boolean,
        wifiEnabled: Boolean,
        verifyState: Int,
        connectedSsid: String?,
        verifiedSsid: String?
    ): Phase {
        if (!wifiConnected) {
            return if (wifiEnabled) Phase.NOT_CONNECTED else Phase.WIFI_OFF
        }
        if (connectedSsid != null && verifiedSsid != null && connectedSsid != verifiedSsid) {
            return Phase.CONNECTED
        }
        return when (verifyState) {
            ConnectivityVerifier.STATE_OK -> Phase.INTERNET_OK
            ConnectivityVerifier.STATE_PORTAL -> Phase.SIGN_IN
            ConnectivityVerifier.STATE_NO_INTERNET -> Phase.NO_INTERNET
            else -> Phase.CONNECTED
        }
    }
}
