package com.wififix.watch;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;

/**
 * Keeps Wear OS from treating a captive-portal Wi-Fi network as unusable.
 *
 * Wear OS ships with captive_portal_mode=2 (AVOID): after connecting to a network
 * that asks for a portal login (mobile number + OTP), the watch disconnects and
 * permanently blacklists it (NETWORK_SELECTION_DISABLED_NO_INTERNET_PERMANENT).
 * Setting captive_portal_mode=0 (IGNORE) stops that check so the saved network
 * stays usable.
 */
public final class Fixer {

    public static final String KEY_PORTAL_MODE = "captive_portal_mode";
    public static final String KEY_AVOID_BAD_WIFI = "network_avoid_bad_wifi";

    private static final String TAG = "WifiFix";
    private static final String PREFS = "wifi_fix";
    private static final String KEY_LAST_APPLY = "last_apply";
    private static final String KEY_LAST_CHANGED = "last_changed";

    private Fixer() {
    }

    public static boolean hasPermission(Context context) {
        return context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static int portalMode(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), KEY_PORTAL_MODE, -1);
    }

    public static long lastApply(Context context) {
        return prefs(context).getLong(KEY_LAST_APPLY, 0L);
    }

    public static boolean lastApplyChanged(Context context) {
        return prefs(context).getBoolean(KEY_LAST_CHANGED, false);
    }

    /**
     * Applies the fix. Returns true when a setting actually had to be changed.
     */
    public static boolean apply(Context context) {
        ContentResolver cr = context.getContentResolver();
        boolean changed = false;
        try {
            if (Settings.Global.getInt(cr, KEY_PORTAL_MODE, -1) != 0) {
                Settings.Global.putInt(cr, KEY_PORTAL_MODE, 0);
                changed = true;
            }
            if (Settings.Global.getInt(cr, KEY_AVOID_BAD_WIFI, -1) != 0) {
                Settings.Global.putInt(cr, KEY_AVOID_BAD_WIFI, 0);
                changed = true;
            }
        } catch (SecurityException e) {
            Log.e(TAG, "WRITE_SECURE_SETTINGS not granted", e);
            return false;
        }
        prefs(context).edit()
                .putLong(KEY_LAST_APPLY, System.currentTimeMillis())
                .putBoolean(KEY_LAST_CHANGED, changed)
                .apply();
        if (changed) {
            Log.i(TAG, "Applied captive_portal_mode=0");
        }
        return changed;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
