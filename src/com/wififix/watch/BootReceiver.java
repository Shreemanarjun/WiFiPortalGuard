package com.wififix.watch;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Re-applies the fix and re-arms the schedule whenever Wear OS boots up. */
public final class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        Fixer.apply(context);
        Scheduler.schedule(context);
    }
}
