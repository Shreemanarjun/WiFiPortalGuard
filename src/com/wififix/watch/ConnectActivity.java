package com.wififix.watch;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.method.PasswordTransformationMethod;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Connect to one network: password -> system suggestion -> connected -> verify internet. */
public final class ConnectActivity extends Activity {

    public static final String EXTRA_SSID = "ssid";
    public static final String EXTRA_SECURITY = "security";

    private static final int REQ_PERMISSIONS = 1;
    private static final int COLOR_ACCENT = 0xFF7CE0A3;
    private static final int COLOR_WARNING = 0xFFFFC46B;
    private static final int COLOR_DANGER = 0xFFFF8A80;
    private static final int COLOR_IDLE = 0xFF94A39B;

    private static final long CONNECT_TIMEOUT_MS = 180000L;
    private static final long POLL_INTERVAL_MS = 800L;
    private static final long SLOW_SCAN_HINT_MS = 8000L;
    private static final long FORGET_SETTLE_MS = 1500L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private String ssid;
    private String security;
    private boolean secured;

    private TextView statusView;
    private TextView portalView;
    private EditText passwordView;
    private TextView showToggle;
    private TextView primaryButton;
    private LinearLayout connectedActions;

    private boolean showingPassword;
    private boolean connecting;
    private boolean connectedState;
    private boolean verifying;
    private boolean destroyed;
    private long connectStartedAt;
    private boolean slowHintShown;

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (destroyed || !connecting) {
                return;
            }
            if (ssid.equals(WifiConnector.currentSsid(ConnectActivity.this))) {
                connecting = false;
                enterConnectedState();
                return;
            }
            long elapsed = SystemClock.uptimeMillis() - connectStartedAt;
            if (elapsed > CONNECT_TIMEOUT_MS) {
                connecting = false;
                showInputState(getString(R.string.connect_timeout), COLOR_WARNING);
                return;
            }
            if (elapsed > SLOW_SCAN_HINT_MS && !slowHintShown) {
                slowHintShown = true;
                setStatus(getString(R.string.connecting_wait), COLOR_ACCENT);
            }
            handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    private final Runnable forgetTask = new Runnable() {
        @Override
        public void run() {
            if (destroyed) {
                return;
            }
            if (ssid.equals(WifiConnector.currentSsid(ConnectActivity.this))) {
                setStatus(getString(R.string.saved_network_stays), COLOR_WARNING);
                portalView.setVisibility(View.GONE);
            } else {
                showInputState(getString(R.string.forgotten), COLOR_IDLE);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ssid = getIntent().getStringExtra(EXTRA_SSID);
        security = getIntent().getStringExtra(EXTRA_SECURITY);
        if (ssid == null) {
            finish();
            return;
        }
        if (security == null) {
            security = "WPA2";
        }
        secured = !"Open".equals(security) && !"OWE".equals(security);

        setContentView(R.layout.activity_connect);
        TextView ssidView = findViewById(R.id.conn_ssid);
        TextView metaView = findViewById(R.id.conn_meta);
        statusView = findViewById(R.id.conn_status);
        portalView = findViewById(R.id.conn_portal);
        passwordView = findViewById(R.id.conn_password);
        showToggle = findViewById(R.id.conn_show);
        primaryButton = findViewById(R.id.conn_primary);
        connectedActions = findViewById(R.id.conn_secondary_row);

        ssidView.setText(ssid);
        metaView.setText(getString(secured ? R.string.conn_meta_secured : R.string.conn_meta_open,
                security));

        showToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePasswordVisibility();
            }
        });
        primaryButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onPrimaryClicked();
            }
        });
        findViewById(R.id.conn_verify).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                verify();
            }
        });
        findViewById(R.id.conn_forget).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                forget();
            }
        });
        passwordView.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                android.util.Log.d("WifiFix", "editor action=" + actionId + " event="
                        + (event == null ? "null" : event.getKeyCode() + "/" + event.getAction())
                        + " len=" + v.getText().length());
                boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                        && event.getAction() == KeyEvent.ACTION_DOWN;
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO
                        || actionId == EditorInfo.IME_ACTION_SEND || enter) {
                    onPrimaryClicked();
                    return true;
                }
                return false;
            }
        });

        if (ssid.equals(WifiConnector.currentSsid(this))) {
            enterConnectedState();
        } else {
            showInputState(getString(secured ? R.string.enter_password : R.string.open_network_hint),
                    COLOR_IDLE);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_PERMISSIONS && !connectedState && !connecting) {
            setStatus(getString(hasPermission() ? R.string.perm_granted : R.string.permission_missing),
                    hasPermission() ? COLOR_IDLE : COLOR_WARNING);
        }
    }

    private boolean hasPermission() {
        return checkSelfPermission("android.permission.NEARBY_WIFI_DEVICES")
                == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean isSupported() {
        return !"WEP".equals(security) && !"WPA-Enterprise".equals(security);
    }

    private void onPrimaryClicked() {
        if (connecting) {
            cancelConnect();
            return;
        }
        if (connectedState) {
            finish();
            return;
        }
        if (!isSupported()) {
            setStatus(getString(R.string.unsupported_security), COLOR_DANGER);
            return;
        }
        if (!hasPermission()) {
            requestPermissions(new String[]{
                    "android.permission.NEARBY_WIFI_DEVICES",
                    Manifest.permission.ACCESS_FINE_LOCATION
            }, REQ_PERMISSIONS);
            setStatus(getString(R.string.permission_missing), COLOR_WARNING);
            return;
        }
        String password = passwordView.getText().toString();
        if (secured && (password.length() < 8 || password.length() > 63)) {
            setStatus(getString(R.string.password_too_short), COLOR_DANGER);
            return;
        }
        if (!WifiConnector.isWifiEnabled(this)) {
            setStatus(getString(R.string.wifi_off), COLOR_DANGER);
            return;
        }
        hideKeyboard();
        startConnect(password);
    }

    private void startConnect(String password) {
        int status = WifiConnector.connect(this, ssid, security, password);
        if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS) {
            enterConnectingState();
            return;
        }
        if (status == WifiConnector.STATUS_SECURITY_EXCEPTION) {
            setStatus(getString(R.string.permission_missing), COLOR_WARNING);
            return;
        }
        if (status == WifiConnector.STATUS_BAD_PASSWORD) {
            setStatus(getString(R.string.password_too_short), COLOR_DANGER);
            return;
        }
        if (status == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED) {
            setStatus(getString(R.string.suggestion_disallowed), COLOR_DANGER);
            return;
        }
        setStatus(getString(R.string.suggestion_add_failed, status), COLOR_DANGER);
    }

    private void enterConnectingState() {
        connecting = true;
        connectedState = false;
        verifying = false;
        slowHintShown = false;
        connectStartedAt = SystemClock.uptimeMillis();
        passwordView.setVisibility(View.GONE);
        showToggle.setVisibility(View.GONE);
        connectedActions.setVisibility(View.GONE);
        portalView.setVisibility(View.GONE);
        primaryButton.setText(R.string.btn_cancel);
        setStatus(getString(R.string.connecting_full), COLOR_ACCENT);
        handler.removeCallbacks(pollTask);
        handler.postDelayed(pollTask, POLL_INTERVAL_MS);
    }

    private void cancelConnect() {
        handler.removeCallbacks(pollTask);
        connecting = false;
        WifiConnector.forget(this, ssid);
        showInputState(getString(R.string.enter_password), COLOR_IDLE);
    }

    private void enterConnectedState() {
        connecting = false;
        connectedState = true;
        passwordView.setVisibility(View.GONE);
        showToggle.setVisibility(View.GONE);
        connectedActions.setVisibility(View.VISIBLE);
        primaryButton.setText(R.string.btn_done);
        portalView.setVisibility(View.GONE);
        verify();
    }

    private void verify() {
        if (verifying) {
            return;
        }
        verifying = true;
        setStatus(getString(R.string.connected_checking), COLOR_ACCENT);
        portalView.setVisibility(View.GONE);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final ConnectivityVerifier.Result result = ConnectivityVerifier.verify();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed) {
                            return;
                        }
                        verifying = false;
                        renderVerification(result);
                    }
                });
            }
        }).start();
    }

    private void renderVerification(ConnectivityVerifier.Result result) {
        if (!ssid.equals(WifiConnector.currentSsid(this))) {
            showInputState(getString(R.string.not_connected_now), COLOR_WARNING);
            return;
        }
        if (result.state == ConnectivityVerifier.STATE_OK) {
            setStatus(getString(R.string.connected_ok), COLOR_ACCENT);
            portalView.setVisibility(View.GONE);
        } else if (result.state == ConnectivityVerifier.STATE_PORTAL) {
            setStatus(getString(R.string.connected_portal), COLOR_WARNING);
            portalView.setText(getString(R.string.portal_hint, shorten(result.portalUrl)));
            portalView.setVisibility(View.VISIBLE);
        } else {
            setStatus(getString(R.string.connected_no_internet), COLOR_WARNING);
            portalView.setVisibility(View.GONE);
        }
    }

    private String shorten(String url) {
        if (url == null) {
            return "";
        }
        return url.length() > 46 ? url.substring(0, 46) + "…" : url;
    }

    private void forget() {
        WifiConnector.forget(this, ssid);
        handler.removeCallbacks(forgetTask);
        handler.postDelayed(forgetTask, FORGET_SETTLE_MS);
    }

    private void showInputState(String message, int color) {
        connecting = false;
        connectedState = false;
        verifying = false;
        passwordView.setVisibility(secured ? View.VISIBLE : View.GONE);
        showToggle.setVisibility(secured ? View.VISIBLE : View.GONE);
        connectedActions.setVisibility(View.GONE);
        primaryButton.setText(R.string.btn_connect);
        portalView.setVisibility(View.GONE);
        setStatus(message, color);
    }

    private void setStatus(String text, int color) {
        statusView.setText(text);
        statusView.setTextColor(color);
    }

    private void togglePasswordVisibility() {
        showingPassword = !showingPassword;
        passwordView.setTransformationMethod(showingPassword
                ? null : PasswordTransformationMethod.getInstance());
        passwordView.setSelection(passwordView.getText().length());
        showToggle.setText(showingPassword ? R.string.hide_password : R.string.show_password);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(passwordView.getWindowToken(), 0);
        }
        passwordView.clearFocus();
    }
}
