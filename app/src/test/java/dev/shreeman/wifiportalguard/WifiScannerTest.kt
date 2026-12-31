package dev.shreeman.wifiportalguard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiScannerTest {

    @Test
    fun securityLabelCoverage() {
        assertEquals("Open", WifiScanner.securityLabel(null))
        assertEquals("Open", WifiScanner.securityLabel(""))
        assertEquals("Open", WifiScanner.securityLabel("[ESS]"))
        assertEquals("WPA2", WifiScanner.securityLabel("[WPA-PSK-CCMP][WPA2-PSK-CCMP][ESS]"))
        assertEquals("WPA2", WifiScanner.securityLabel("[WPA2-PSK-CCMP][RSN-PSK-CCMP][ESS]"))
        assertEquals("WPA3", WifiScanner.securityLabel("[RSN-SAE-CCMP][ESS]"))
        assertEquals(
            "WPA2/WPA3",
            WifiScanner.securityLabel("[WPA2-PSK-CCMP][RSN-PSK-CCMP][RSN-SAE-CCMP][ESS]")
        )
        assertEquals("OWE", WifiScanner.securityLabel("[RSN-OWE-CCMP][ESS]"))
        assertEquals("WPA-Enterprise", WifiScanner.securityLabel("[WPA2-EAP-CCMP][RSN-EAP-CCMP]"))
        assertEquals("WEP", WifiScanner.securityLabel("[WEP]"))
    }

    @Test
    fun rssiLevelBoundaries() {
        assertEquals(4, WifiScanner.levelForRssi(-30))
        assertEquals(4, WifiScanner.levelForRssi(-55))
        assertEquals(3, WifiScanner.levelForRssi(-56))
        assertEquals(3, WifiScanner.levelForRssi(-66))
        assertEquals(2, WifiScanner.levelForRssi(-67))
        assertEquals(2, WifiScanner.levelForRssi(-77))
        assertEquals(1, WifiScanner.levelForRssi(-78))
        assertEquals(1, WifiScanner.levelForRssi(-88))
        assertEquals(0, WifiScanner.levelForRssi(-89))
        assertEquals(0, WifiScanner.levelForRssi(-100))
    }

    @Test
    fun mergeCandidatesKeepsStrongestDuplicate() {
        val merged = WifiScanner.mergeCandidates(
            listOf(
                WifiScanner.Candidate("Home", "[WPA2-PSK-CCMP]", -80),
                WifiScanner.Candidate("Home", "[WPA2-PSK-CCMP]", -50),
                WifiScanner.Candidate("", "[ESS]", -40),
                WifiScanner.Candidate("Cafe", "[ESS]", -70),
            )
        )
        assertEquals(2, merged.size)
        assertEquals("Home", merged[0].ssid)
        assertEquals(4, merged[0].level)
        assertEquals("WPA2", merged[0].security)
        assertTrue(merged[0].secured)
        assertEquals("Cafe", merged[1].ssid)
        assertEquals(2, merged[1].level)
        assertEquals("Open", merged[1].security)
        assertFalse(merged[1].secured)
    }

    @Test
    fun mergeCandidatesSortsBySignalThenName() {
        val merged = WifiScanner.mergeCandidates(
            listOf(
                WifiScanner.Candidate("Zeta", "[WPA2-PSK-CCMP]", -60),
                WifiScanner.Candidate("alpha", "[WPA2-PSK-CCMP]", -60),
                WifiScanner.Candidate("Strong", "[ESS]", -40),
                WifiScanner.Candidate("Weak", "[ESS]", -95),
            )
        )
        assertEquals(listOf("Strong", "alpha", "Zeta", "Weak"), merged.map { it.ssid })
    }

    @Test
    fun mergeCandidatesHandlesEmptyInput() {
        assertTrue(WifiScanner.mergeCandidates(emptyList()).isEmpty())
        assertTrue(WifiScanner.toNetworks(null).isEmpty())
        assertTrue(WifiScanner.toNetworks(emptyList()).isEmpty())
    }

    @Test
    fun supportedSecurityTypes() {
        assertTrue(WifiScanner.isSupported("Open"))
        assertTrue(WifiScanner.isSupported("OWE"))
        assertTrue(WifiScanner.isSupported("WPA2"))
        assertTrue(WifiScanner.isSupported("WPA3"))
        assertTrue(WifiScanner.isSupported("WPA2/WPA3"))
        assertFalse(WifiScanner.isSupported("WEP"))
        assertFalse(WifiScanner.isSupported("WPA-Enterprise"))
    }
}
