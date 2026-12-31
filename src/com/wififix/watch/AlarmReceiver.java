package com.wififix.watch;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Runs every 15 minutes from the alarm schedule, re-applies and re-arms. */
public final class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        Fixer.apply(context);
        Scheduler.schedule(context);
    }
}
