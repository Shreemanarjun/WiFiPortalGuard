package dev.shreeman.wifiportalguard

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Checks whether the active connection really reaches the internet (or is behind a portal). */
object ConnectivityVerifier {

    const val STATE_OK = 0
    const val STATE_PORTAL = 1
    const val STATE_NO_INTERNET = 2

    const val HTTP_PROBE = "http://connectivitycheck.gstatic.com/generate_204"
    const val HTTPS_PROBE = "https://connectivitycheck.gstatic.com/generate_204"

    data class Result(val state: Int, val portalUrl: String?, val code: Int)

    fun verify(httpProbe: String = HTTP_PROBE, httpsProbe: String = HTTPS_PROBE): Result {
        val http = probe(httpProbe)
        if (http.state != STATE_NO_INTERNET) return http
        val https = probe(httpsProbe)
        if (https.state == STATE_OK) return https
        return if (http.code != 0) http else https
    }

    private fun probe(url: String): Result {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 4500
                readTimeout = 4500
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Connection", "close")
            }
            val code = conn.responseCode
            when {
                code == HttpURLConnection.HTTP_NO_CONTENT -> Result(STATE_OK, null, code)
                code in 300..399 -> Result(STATE_PORTAL, conn.getHeaderField("Location") ?: url, code)
                else -> Result(STATE_NO_INTERNET, null, code)
            }
        } catch (e: IOException) {
            Result(STATE_NO_INTERNET, null, 0)
        } finally {
            conn?.disconnect()
        }
    }
}
