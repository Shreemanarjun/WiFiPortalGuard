package dev.shreeman.wifiportalguard

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class ConnectivityVerifierTest {

    private val servers = mutableListOf<TinyHttpServer>()

    /** Minimal HTTP/1.1 responder; ServerSocket keeps the test free of extra dependencies. */
    private class TinyHttpServer(private val code: Int, private val location: String? = null) {
        private val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val url = "http://127.0.0.1:${server.localPort}/generate_204"
        private val thread = Thread {
            try {
                while (!server.isClosed) {
                    respond(server.accept())
                }
            } catch (e: Exception) {
                // server closed
            }
        }.apply {
            isDaemon = true
            start()
        }

        private fun respond(socket: Socket) {
            socket.use { s ->
                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                var line = reader.readLine()
                while (line != null && line.isNotEmpty()) {
                    line = reader.readLine()
                }
                val header = buildString {
                    append("HTTP/1.1 ").append(code).append(" Status\r\n")
                    if (location != null) append("Location: ").append(location).append("\r\n")
                    append("Content-Length: 0\r\n")
                    append("Connection: close\r\n\r\n")
                }
                s.getOutputStream().write(header.toByteArray())
                s.getOutputStream().flush()
            }
        }

        fun stop() {
            try {
                server.close()
            } catch (e: Exception) {
                // already closed
            }
        }
    }

    private fun serve(code: Int, location: String? = null): String {
        val server = TinyHttpServer(code, location)
        servers += server
        return server.url
    }

    private fun closedPortUrl(): String {
        val socket = ServerSocket(0)
        val port = socket.localPort
        socket.close()
        return "http://127.0.0.1:$port/generate_204"
    }

    @After
    fun tearDown() {
        servers.forEach { it.stop() }
    }

    @Test
    fun noContentIsOk() {
        val url = serve(204)
        val result = ConnectivityVerifier.verify(url, url)
        assertEquals(ConnectivityVerifier.STATE_OK, result.state)
        assertEquals(204, result.code)
        assertNull(result.portalUrl)
    }

    @Test
    fun redirectIsPortalWithLocation() {
        val url = serve(302, "http://portal.example/login?token=abc")
        val result = ConnectivityVerifier.verify(url, url)
        assertEquals(ConnectivityVerifier.STATE_PORTAL, result.state)
        assertEquals("http://portal.example/login?token=abc", result.portalUrl)
        assertEquals(302, result.code)
    }

    @Test
    fun redirectWithoutLocationFallsBackToProbeUrl() {
        val url = serve(301)
        val result = ConnectivityVerifier.verify(url, url)
        assertEquals(ConnectivityVerifier.STATE_PORTAL, result.state)
        assertEquals(url, result.portalUrl)
    }

    @Test
    fun httpFailureWithHttpsOkIsOk() {
        val bad = serve(200)
        val good = serve(204)
        val result = ConnectivityVerifier.verify(bad, good)
        assertEquals(ConnectivityVerifier.STATE_OK, result.state)
        assertEquals(204, result.code)
    }

    @Test
    fun bothProbesFailingReportsHttpCode() {
        val http = serve(500)
        val https = serve(503)
        val result = ConnectivityVerifier.verify(http, https)
        assertEquals(ConnectivityVerifier.STATE_NO_INTERNET, result.state)
        assertEquals(500, result.code)
        assertNull(result.portalUrl)
    }

    @Test
    fun unreachableNetworkReportsZeroCode() {
        val dead = closedPortUrl()
        val result = ConnectivityVerifier.verify(dead, dead)
        assertEquals(ConnectivityVerifier.STATE_NO_INTERNET, result.state)
        assertEquals(0, result.code)
    }

    @Test
    fun unreachableHttpWithWorkingHttpsIsOk() {
        val dead = closedPortUrl()
        val good = serve(204)
        val result = ConnectivityVerifier.verify(dead, good)
        assertEquals(ConnectivityVerifier.STATE_OK, result.state)
    }

    @Test
    fun unreachableHttpAndHttpsFailingReportsHttpsCode() {
        val dead = closedPortUrl()
        val failing = serve(503)
        // http fails without a status code (0), https answers 503 -> report the https code
        val result = ConnectivityVerifier.verify(dead, failing)
        assertEquals(ConnectivityVerifier.STATE_NO_INTERNET, result.state)
        assertEquals(503, result.code)
    }
}
