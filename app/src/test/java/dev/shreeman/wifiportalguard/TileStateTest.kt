package dev.shreeman.wifiportalguard

import org.junit.Assert.assertEquals
import org.junit.Test

class TileStateTest {

    @Test
    fun wifiOffAndDisconnected() {
        assertEquals(
            TileState.Phase.WIFI_OFF,
            TileState.phase(false, false, ConnectivityVerifier.STATE_OK, null, null)
        )
        assertEquals(
            TileState.Phase.NOT_CONNECTED,
            TileState.phase(false, true, ConnectivityVerifier.STATE_OK, null, null)
        )
    }

    @Test
    fun connectedPhases() {
        assertEquals(
            TileState.Phase.INTERNET_OK,
            TileState.phase(true, true, ConnectivityVerifier.STATE_OK, "Home", "Home")
        )
        assertEquals(
            TileState.Phase.SIGN_IN,
            TileState.phase(true, true, ConnectivityVerifier.STATE_PORTAL, "Home", "Home")
        )
        assertEquals(
            TileState.Phase.NO_INTERNET,
            TileState.phase(true, true, ConnectivityVerifier.STATE_NO_INTERNET, "Home", "Home")
        )
        assertEquals(
            TileState.Phase.CONNECTED,
            TileState.phase(true, true, -1, "Home", "Home")
        )
    }

    @Test
    fun staleVerificationForAnotherNetworkIsIgnored() {
        assertEquals(
            TileState.Phase.CONNECTED,
            TileState.phase(true, true, ConnectivityVerifier.STATE_OK, "New", "Old")
        )
    }

    @Test
    fun unknownSsidStillUsesVerificationState() {
        assertEquals(
            TileState.Phase.INTERNET_OK,
            TileState.phase(true, true, ConnectivityVerifier.STATE_OK, null, null)
        )
        assertEquals(
            TileState.Phase.SIGN_IN,
            TileState.phase(true, true, ConnectivityVerifier.STATE_PORTAL, null, "")
        )
    }
}
