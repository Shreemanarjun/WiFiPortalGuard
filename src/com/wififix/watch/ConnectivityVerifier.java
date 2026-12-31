package com.wififix.watch;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

/** Checks whether the active connection really reaches the internet (or is behind a portal). */
public final class ConnectivityVerifier {

    public static final int STATE_OK = 0;
    public static final int STATE_PORTAL = 1;
    public static final int STATE_NO_INTERNET = 2;

    public static final class Result {
        public final int state;
        public final String portalUrl;
        public final int code;

        Result(int state, String portalUrl, int code) {
            this.state = state;
            this.portalUrl = portalUrl;
            this.code = code;
        }
    }

    private static final String HTTP_PROBE = "http://connectivitycheck.gstatic.com/generate_204";
    private static final String HTTPS_PROBE = "https://connectivitycheck.gstatic.com/generate_204";

    private ConnectivityVerifier() {
    }

    public static Result verify() {
        Result http = probe(HTTP_PROBE);
        if (http.state != STATE_NO_INTERNET) {
            return http;
        }
        Result https = probe(HTTPS_PROBE);
        if (https.state == STATE_OK) {
            return https;
        }
        return http.code != 0 ? http : https;
    }

    private static Result probe(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setUseCaches(false);
            conn.setRequestProperty("Cache-Control", "no-cache");
            conn.setRequestProperty("Connection", "close");
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_NO_CONTENT) {
                return new Result(STATE_OK, null, code);
            }
            if (code >= 300 && code < 400) {
                String location = conn.getHeaderField("Location");
                return new Result(STATE_PORTAL, location == null ? url : location, code);
            }
            return new Result(STATE_NO_INTERNET, null, code);
        } catch (IOException e) {
            return new Result(STATE_NO_INTERNET, null, 0);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
