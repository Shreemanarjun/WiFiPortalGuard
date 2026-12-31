package com.wififix.watch;

import android.content.Context;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Turns raw scan results into a deduplicated, signal-sorted list of networks. */
public final class WifiScanner {

    public static final class Network {
        public final String ssid;
        public final String security;
        public final int level;
        public final boolean secured;

        Network(String ssid, String security, int level, boolean secured) {
            this.ssid = ssid;
            this.security = security;
            this.level = level;
            this.secured = secured;
        }
    }

    private WifiScanner() {
    }

    public static List<Network> toNetworks(List<ScanResult> results) {
        Map<String, ScanResult> best = new LinkedHashMap<>();
        if (results != null) {
            for (ScanResult r : results) {
                if (r.SSID == null || r.SSID.isEmpty()) {
                    continue;
                }
                ScanResult previous = best.get(r.SSID);
                if (previous == null || r.level > previous.level) {
                    best.put(r.SSID, r);
                }
            }
        }
        List<Network> networks = new ArrayList<>();
        for (ScanResult r : best.values()) {
            String security = securityLabel(r.capabilities);
            int level = WifiManager.calculateSignalLevel(r.level, 5);
            networks.add(new Network(r.SSID, security, level, !"Open".equals(security)));
        }
        Collections.sort(networks, new Comparator<Network>() {
            @Override
            public int compare(Network a, Network b) {
                if (a.level != b.level) {
                    return b.level - a.level;
                }
                return a.ssid.compareToIgnoreCase(b.ssid);
            }
        });
        return networks;
    }

    public static String securityLabel(String capabilities) {
        String c = capabilities == null ? "" : capabilities;
        boolean sae = c.contains("SAE");
        boolean psk = c.contains("PSK");
        boolean owe = c.contains("OWE");
        boolean wep = c.contains("WEP");
        boolean eap = c.contains("EAP");
        if (sae && psk) {
            return "WPA2/WPA3";
        }
        if (sae) {
            return "WPA3";
        }
        if (owe) {
            return "OWE";
        }
        if (eap) {
            return "WPA-Enterprise";
        }
        if (psk) {
            return "WPA2";
        }
        if (wep) {
            return "WEP";
        }
        return "Open";
    }
}
