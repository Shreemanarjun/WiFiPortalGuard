package dev.shreeman.wifiportalguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Re-applies the guard when Wear OS (re)boots, including direct boot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Fixer.start(context)
        TileRefresh.refresh(context)
    }
}
