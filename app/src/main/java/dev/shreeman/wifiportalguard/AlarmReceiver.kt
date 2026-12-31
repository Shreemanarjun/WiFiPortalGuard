package dev.shreeman.wifiportalguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Hourly backup from the alarm schedule. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Fixer.start(context)
        TileRefresh.refresh(context)
    }
}
