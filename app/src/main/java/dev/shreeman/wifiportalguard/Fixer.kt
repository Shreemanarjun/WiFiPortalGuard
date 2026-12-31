package dev.shreeman.wifiportalguard

import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log

/**
 * Keeps Wear OS from treating a captive-portal Wi-Fi network as unusable.
 *
 * Wear OS ships with captive_portal_mode=2 (AVOID): after connecting to a network
 * that asks for a portal login (mobile number + OTP), the watch disconnects and
 * permanently blacklists it. Setting captive_portal_mode=0 (IGNORE) stops that,
 * and a ContentObserver puts it back the instant anything resets it.
 */
object Fixer {

    const val KEY_PORTAL_MODE = "captive_portal_mode"
    const val KEY_AVOID_BAD_WIFI = "network_avoid_bad_wifi"

    private const val TAG = "PortalGuard"
    private const val PREFS = "portal_guard"
    private const val KEY_LAST_APPLY = "last_apply"
    private const val KEY_LAST_CHANGED = "last_changed"
    private const val KEY_VERIFY_STATE = "last_verify_state"
    private const val KEY_VERIFY_SSID = "last_verify_ssid"
    private const val KEY_VERIFY_TIME = "last_verify_time"

    @Volatile
    private var observerRegistered = false

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    fun portalMode(context: Context): Int =
        Settings.Global.getInt(context.contentResolver, KEY_PORTAL_MODE, -1)

    fun lastApply(context: Context): Long = prefs(context).getLong(KEY_LAST_APPLY, 0L)

    fun lastApplyChanged(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LAST_CHANGED, false)

    fun verifyState(context: Context): Int = prefs(context).getInt(KEY_VERIFY_STATE, -1)

    fun verifySsid(context: Context): String = prefs(context).getString(KEY_VERIFY_SSID, "") ?: ""

    fun verifyTime(context: Context): Long = prefs(context).getLong(KEY_VERIFY_TIME, 0L)

    /** Applies the fix. Returns true when a setting actually had to be changed. */
    @Synchronized
    fun apply(context: Context): Boolean {
        val cr: ContentResolver = context.contentResolver
        var changed = false
        try {
            if (Settings.Global.getInt(cr, KEY_PORTAL_MODE, -1) != 0) {
                Settings.Global.putInt(cr, KEY_PORTAL_MODE, 0)
                changed = true
            }
            if (Settings.Global.getInt(cr, KEY_AVOID_BAD_WIFI, -1) != 0) {
                Settings.Global.putInt(cr, KEY_AVOID_BAD_WIFI, 0)
                changed = true
            }
        } catch (e: RuntimeException) {
            Log.e(TAG, "Cannot apply portal guard", e)
            return false
        }
        val now = System.currentTimeMillis()
        val prefs = prefs(context)
        if (changed) {
            prefs.edit()
                .putLong(KEY_LAST_APPLY, now)
                .putBoolean(KEY_LAST_CHANGED, true)
                .apply()
            Log.i(TAG, "Applied captive_portal_mode=0")
            return true
        }
        // Observer callbacks call apply() often; only touch prefs once a minute.
        if (now - prefs.getLong(KEY_LAST_APPLY, 0L) > 60_000L) {
            prefs.edit()
                .putLong(KEY_LAST_APPLY, now)
                .putBoolean(KEY_LAST_CHANGED, false)
                .apply()
        }
        return false
    }

    fun storeVerification(context: Context, state: Int, ssid: String?) {
        prefs(context).edit()
            .putInt(KEY_VERIFY_STATE, state)
            .putString(KEY_VERIFY_SSID, ssid ?: "")
            .putLong(KEY_VERIFY_TIME, System.currentTimeMillis())
            .apply()
    }

    /**
     * Applies the fix, schedules the hourly backup and watches for Wear OS touching
     * the portal settings so the guard is restored instantly.
     */
    fun start(context: Context) {
        val app = context.applicationContext
        apply(app)
        Scheduler.schedule(app)
        synchronized(this) {
            if (observerRegistered) return
            observerRegistered = true
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    apply(app)
                }
            }
            app.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(KEY_PORTAL_MODE), false, observer
            )
            app.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(KEY_AVOID_BAD_WIFI), false, observer
            )
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        // Device-protected storage keeps working in direct boot (LOCKED_BOOT_COMPLETED).
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
