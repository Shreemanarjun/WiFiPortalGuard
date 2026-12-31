package com.wififix.watch;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/**
 * Re-applies the fix on a schedule, because Wear OS on dual-chip watches can
 * reset captive_portal_mode back to 2 when it re-initialises after deep sleep.
 */
public final class Scheduler {

    /** 15 minutes is the minimum useful interval for doze-safe alarms and periodic jobs. */
    private static final long INTERVAL_MS = 15 * 60 * 1000L;
    private static final int JOB_ID = 0x5749;
    private static final int ALARM_REQUEST = 0x5749;

    private Scheduler() {
    }

    public static void schedule(Context context) {
        scheduleAlarm(context);
        scheduleJob(context);
    }

    private static void scheduleAlarm(Context context) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am == null) {
            return;
        }
        PendingIntent pi = PendingIntent.getBroadcast(context, ALARM_REQUEST,
                new Intent(context, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + INTERVAL_MS, pi);
    }

    private static void scheduleJob(Context context) {
        JobScheduler js = context.getSystemService(JobScheduler.class);
        if (js == null || js.getPendingJob(JOB_ID) != null) {
            return;
        }
        JobInfo job = new JobInfo.Builder(JOB_ID,
                new ComponentName(context, PeriodicJobService.class))
                .setPeriodic(INTERVAL_MS)
                .setPersisted(true)
                .build();
        js.schedule(job);
    }
}
