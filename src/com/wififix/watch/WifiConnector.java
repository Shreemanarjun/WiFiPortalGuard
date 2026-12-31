package com.wififix.watch;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small wrapper around ConnectivityManager and Wi-Fi network suggestions. */
public final class WifiConnector {

    /** Returned when the suggestion API refused the request before reaching the framework. */
    public static final int STATUS_BAD_PASSWORD = -1;
    public static final int STATUS_SECURITY_EXCEPTION = -2;

    private WifiConnector() {
    }

    /** True when the active default network is Wi-Fi (SSID may still be hidden). */
    public static boolean isWifiConnected(Context context) {
        ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
        if (cm == null) {
            return false;
        }
        Network active = cm.getActiveNetwork();
        if (active == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(active);
        return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
    }

    /**
     * SSID of the active Wi-Fi network, or null when not on Wi-Fi.
     * WifiManager#getConnectionInfo is used because the WifiInfo attached to
     * NetworkCapabilities hides the SSID on Wear OS even with location granted.
     */
    @SuppressWarnings("deprecation")
    public static String currentSsid(Context context) {
        if (!isWifiConnected(context)) {
            return null;
        }
        WifiManager wm = context.getSystemService(WifiManager.class);
        if (wm == null) {
            return null;
        }
        try {
            return cleanSsid(wm.getConnectionInfo().getSSID());
        } catch (SecurityException e) {
            return null;
        }
    }

    public static boolean isWifiEnabled(Context context) {
        WifiManager wm = context.getSystemService(WifiManager.class);
        return wm != null && wm.isWifiEnabled();
    }

    /**
     * Suggests the network to the system (the only way a normal app can connect on
     * Android 10+). Returns a WifiManager.STATUS_NETWORK_SUGGESTIONS_* code.
     */
    public static int connect(Context context, String ssid, String security, String password) {
        WifiManager wm = context.getSystemService(WifiManager.class);
        if (wm == null) {
            return STATUS_SECURITY_EXCEPTION;
        }
        WifiNetworkSuggestion suggestion;
        try {
            WifiNetworkSuggestion.Builder builder =
                    new WifiNetworkSuggestion.Builder().setSsid(ssid);
            boolean sae = security.contains("WPA3");
            boolean psk = security.contains("WPA2") || "WPA-Enterprise".equals(security)
                    || "WEP".equals(security);
            if (sae && psk) {
                builder.setWpa2Passphrase(password);
                builder.setWpa3Passphrase(password);
            } else if (sae) {
                builder.setWpa3Passphrase(password);
            } else if (psk) {
                builder.setWpa2Passphrase(password);
            }
            suggestion = builder.build();
        } catch (IllegalArgumentException e) {
            return STATUS_BAD_PASSWORD;
        }
        try {
            forget(context, ssid); // replace any older suggestion for this SSID (new password)
            return wm.addNetworkSuggestions(Collections.singletonList(suggestion));
        } catch (SecurityException e) {
            return STATUS_SECURITY_EXCEPTION;
        }
    }

    /** Removes app suggestions for this SSID. Saved system networks are left alone. */
    public static void forget(Context context, String ssid) {
        WifiManager wm = context.getSystemService(WifiManager.class);
        if (wm == null) {
            return;
        }
        try {
            List<WifiNetworkSuggestion> current = wm.getNetworkSuggestions();
            if (current == null || current.isEmpty()) {
                return;
            }
            List<WifiNetworkSuggestion> toRemove = new ArrayList<>();
            for (WifiNetworkSuggestion s : current) {
                if (ssid.equals(s.getSsid())) {
                    toRemove.add(s);
                }
            }
            if (!toRemove.isEmpty()) {
                wm.removeNetworkSuggestions(toRemove);
            }
        } catch (SecurityException ignored) {
            // nothing we can do without the permission
        }
    }

    private static String cleanSsid(String raw) {
        if (raw == null || raw.isEmpty()
                || (raw.startsWith("<") && raw.endsWith(">"))) {
            return null;
        }
        if (raw.length() >= 2 && raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
            return raw.substring(1, raw.length() - 1);
        }
        return raw;
    }
}
