package dev.shreeman.wifiportalguard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SsidTest {

    @Test
    fun stripsQuotes() {
        assertEquals("Wifi Dabba", cleanSsid("\"Wifi Dabba\""))
        assertEquals("My \"quoted\" net", cleanSsid("\"My \"quoted\" net\""))
    }

    @Test
    fun placeholderValuesBecomeNull() {
        assertNull(cleanSsid("<unknown ssid>"))
        assertNull(cleanSsid("<unknown>"))
        assertNull(cleanSsid("<>"))
        assertNull(cleanSsid(null))
        assertNull(cleanSsid(""))
    }

    @Test
    fun keepsPlainValues() {
        assertEquals("plain", cleanSsid("plain"))
        assertEquals("\"odd", cleanSsid("\"odd"))
        assertEquals("odd\"", cleanSsid("odd\""))
    }
}
