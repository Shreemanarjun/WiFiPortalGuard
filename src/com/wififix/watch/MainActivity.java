package com.wififix.watch;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Main screen: connection status, portal guard, and the nearby Wi-Fi network list. */
public final class MainActivity extends Activity {

    private static final int REQ_PERMISSIONS = 1;
    private static final int COLOR_ACCENT = 0xFF7CE0A3;
    private static final int COLOR_WARNING = 0xFFFFC46B;
    private static final int COLOR_IDLE = 0xFF94A39B;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private ListView listView;
    private NetworksAdapter adapter;
    private TextView statusTitle;
    private TextView statusSsid;
    private TextView statusDetail;
    private TextView guardButton;
    private TextView scanStatus;
    private TextView clock;

    private ConnectivityManager connectivityManager;
    private WifiManager wifiManager;

    private String connectedSsid;
    private boolean wifiConnected;
    private ConnectivityVerifier.Result verification;
    private String verifiedSsid;
    private boolean verifying;
    private boolean resumed;
    private boolean askedPermissions;
    private boolean scanReceiverRegistered;
    private boolean networkCallbackRegistered;
    private long lastScanRequest;

    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    postConnectivityChanged();
                }

                @Override
                public void onLost(Network network) {
                    postConnectivityChanged();
                }

                @Override
                public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                    postConnectivityChanged();
                }
            };

    private void postConnectivityChanged() {
        handler.post(new Runnable() {
            @Override
            public void run() {
                onConnectivityChanged();
            }
        });
    }

    private final BroadcastReceiver scanReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadScanResults();
        }
    };

    private final Runnable scanTimeout = new Runnable() {
        @Override
        public void run() {
            loadScanResults();
        }
    };

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, 30000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        connectivityManager = getSystemService(ConnectivityManager.class);
        wifiManager = getSystemService(WifiManager.class);

        listView = findViewById(R.id.network_list);
        View header = getLayoutInflater().inflate(R.layout.header_status, listView, false);
        listView.addHeaderView(header, null, false);
        statusTitle = header.findViewById(R.id.status_title);
        statusSsid = header.findViewById(R.id.status_ssid);
        statusDetail = header.findViewById(R.id.status_detail);
        guardButton = header.findViewById(R.id.btn_guard);
        scanStatus = header.findViewById(R.id.scan_status);
        clock = header.findViewById(R.id.clock);

        adapter = new NetworksAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                WifiScanner.Network network = adapter.getItem(position - 1);
                if (network == null) {
                    return;
                }
                Intent intent = new Intent(MainActivity.this, ConnectActivity.class);
                intent.putExtra(ConnectActivity.EXTRA_SSID, network.ssid);
                intent.putExtra(ConnectActivity.EXTRA_SECURITY, network.security);
                startActivity(intent);
            }
        });

        header.findViewById(R.id.btn_scan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestScan(true);
            }
        });
        header.findViewById(R.id.btn_verify).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                verifyNow();
            }
        });
        guardButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean changed = Fixer.apply(MainActivity.this);
                Scheduler.schedule(MainActivity.this);
                if (!Fixer.hasPermission(MainActivity.this)) {
                    Toast.makeText(MainActivity.this, R.string.guard_needs_adb,
                            Toast.LENGTH_LONG).show();
                } else if (changed) {
                    Toast.makeText(MainActivity.this, R.string.guard_on_toast,
                            Toast.LENGTH_SHORT).show();
                }
                refreshStatus();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        Fixer.apply(this);
        Scheduler.schedule(this);
        handler.removeCallbacks(clockTick);
        handler.post(clockTick);
        if (!hasScanPermission() || !hasLocationPermission()) {
            ensurePermissions();
        }
        attachListeners();
        requestScan(false);
        refreshStatus();
        if (wifiConnected) {
            verifyNow();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        handler.removeCallbacks(clockTick);
        handler.removeCallbacks(scanTimeout);
        if (scanReceiverRegistered) {
            unregisterReceiver(scanReceiver);
            scanReceiverRegistered = false;
        }
        if (networkCallbackRegistered) {
            connectivityManager.unregisterNetworkCallback(networkCallback);
            networkCallbackRegistered = false;
        }
    }

    private boolean hasScanPermission() {
        return checkSelfPermission("android.permission.NEARBY_WIFI_DEVICES")
                == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void ensurePermissions() {
        if (askedPermissions) {
            return;
        }
        askedPermissions = true;
        requestPermissions(new String[]{
                "android.permission.NEARBY_WIFI_DEVICES",
                Manifest.permission.ACCESS_FINE_LOCATION
        }, REQ_PERMISSIONS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMISSIONS) {
            return;
        }
        askedPermissions = false;
        if (!resumed) {
            return;
        }
        attachListeners();
        requestScan(true);
        refreshStatus();
        if (wifiConnected) {
            verifyNow();
        }
    }

    private void attachListeners() {
        if (!hasScanPermission()) {
            return;
        }
        if (!scanReceiverRegistered) {
            registerReceiver(scanReceiver,
                    new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION));
            scanReceiverRegistered = true;
        }
        if (!networkCallbackRegistered) {
            NetworkRequest request = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build();
            connectivityManager.registerNetworkCallback(request, networkCallback);
            networkCallbackRegistered = true;
        }
    }

    private void requestScan(boolean force) {
        if (!hasScanPermission()) {
            scanStatus.setText(R.string.perm_needed);
            return;
        }
        if (wifiManager == null || !wifiManager.isWifiEnabled()) {
            adapter.setData(new ArrayList<WifiScanner.Network>());
            scanStatus.setText(R.string.wifi_off_hint);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (!force && now - lastScanRequest < 2500L) {
            return;
        }
        lastScanRequest = now;
        boolean started = wifiManager.startScan();
        scanStatus.setText(R.string.scanning);
        handler.removeCallbacks(scanTimeout);
        handler.postDelayed(scanTimeout, started ? 1500L : 350L);
    }

    private void loadScanResults() {
        if (!resumed || !hasScanPermission() || wifiManager == null) {
            return;
        }
        List<ScanResult> results;
        try {
            results = wifiManager.getScanResults();
        } catch (SecurityException e) {
            scanStatus.setText(R.string.perm_needed);
            return;
        }
        List<WifiScanner.Network> networks = WifiScanner.toNetworks(results);
        adapter.setData(networks);
        scanStatus.setText(networks.isEmpty() ? getString(R.string.no_networks) : "");
        refreshStatus();
    }

    private void refreshStatus() {
        connectedSsid = WifiConnector.currentSsid(this);
        wifiConnected = WifiConnector.isWifiConnected(this);
        boolean wifiOn = WifiConnector.isWifiEnabled(this);

        if (wifiConnected) {
            statusTitle.setText(R.string.status_connected);
            statusTitle.setTextColor(COLOR_ACCENT);
            statusSsid.setText(connectedSsid != null
                    ? connectedSsid : getString(R.string.unknown_network));
        } else if (!wifiOn) {
            statusTitle.setText(R.string.status_wifi_off);
            statusTitle.setTextColor(COLOR_IDLE);
            statusSsid.setText("");
        } else {
            statusTitle.setText(R.string.status_not_connected);
            statusTitle.setTextColor(COLOR_IDLE);
            statusSsid.setText("");
        }

        String verifyKey = connectedSsid != null ? connectedSsid : "";
        if (wifiConnected) {
            if (verifying) {
                statusDetail.setText(R.string.status_checking);
                statusDetail.setTextColor(COLOR_IDLE);
            } else if (verification != null && verifyKey.equals(verifiedSsid)) {
                if (verification.state == ConnectivityVerifier.STATE_OK) {
                    statusDetail.setText(R.string.status_internet_ok);
                    statusDetail.setTextColor(COLOR_ACCENT);
                } else if (verification.state == ConnectivityVerifier.STATE_PORTAL) {
                    statusDetail.setText(R.string.status_sign_in);
                    statusDetail.setTextColor(COLOR_WARNING);
                } else {
                    statusDetail.setText(R.string.status_no_internet);
                    statusDetail.setTextColor(COLOR_WARNING);
                }
            } else {
                statusDetail.setText(R.string.status_tap_verify);
                statusDetail.setTextColor(COLOR_IDLE);
            }
        } else {
            statusDetail.setText(R.string.status_tap_to_connect);
            statusDetail.setTextColor(COLOR_IDLE);
        }

        boolean guardOn = Fixer.hasPermission(this) && Fixer.portalMode(this) == 0;
        guardButton.setText(guardOn ? R.string.btn_guard_on : R.string.btn_guard_off);
        guardButton.setTextColor(guardOn ? COLOR_ACCENT : COLOR_WARNING);

        adapter.setConnected(connectedSsid);
    }

    private void onConnectivityChanged() {
        if (!resumed) {
            return;
        }
        String previous = connectedSsid;
        boolean wasConnected = wifiConnected;
        refreshStatus();
        if (!wifiConnected) {
            verification = null;
            verifiedSsid = null;
            verifying = false;
        } else if (!wasConnected || verification == null
                || (connectedSsid == null ? previous != null : !connectedSsid.equals(previous))) {
            verifyNow();
        }
        requestScan(false);
    }

    private void verifyNow() {
        if (!wifiConnected || verifying) {
            refreshStatus();
            return;
        }
        verifying = true;
        final String ssidAtStart = connectedSsid != null ? connectedSsid : "";
        refreshStatus();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ConnectivityVerifier.Result result = ConnectivityVerifier.verify();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isDestroyed()) {
                            return;
                        }
                        verifying = false;
                        verification = result;
                        verifiedSsid = ssidAtStart;
                        refreshStatus();
                    }
                });
            }
        }).start();
    }

    private void updateClock() {
        clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
    }

    private final class NetworksAdapter extends BaseAdapter {
        private final List<WifiScanner.Network> items = new ArrayList<>();
        private String connected;

        void setData(List<WifiScanner.Network> networks) {
            items.clear();
            items.addAll(networks);
            notifyDataSetChanged();
        }

        void setConnected(String ssid) {
            if (connected == null ? ssid == null : connected.equals(ssid)) {
                return;
            }
            connected = ssid;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public WifiScanner.Network getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView != null ? convertView
                    : LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_network, parent, false);
            WifiScanner.Network network = getItem(position);
            boolean isConnected = network.ssid.equals(connected);

            ((SignalView) view.findViewById(R.id.net_signal)).setLevel(network.level);
            TextView ssidView = view.findViewById(R.id.net_ssid);
            TextView metaView = view.findViewById(R.id.net_meta);
            ImageView lockView = view.findViewById(R.id.net_lock);

            ssidView.setText(network.ssid);
            ssidView.setTextColor(isConnected ? COLOR_ACCENT : 0xFFFFFFFF);
            metaView.setText(isConnected
                    ? getString(R.string.network_meta_connected, network.security)
                    : network.security);
            metaView.setTextColor(isConnected ? COLOR_ACCENT : COLOR_IDLE);
            lockView.setVisibility(network.secured ? View.VISIBLE : View.INVISIBLE);
            return view;
        }
    }
}
