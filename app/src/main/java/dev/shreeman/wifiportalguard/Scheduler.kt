package dev.shreeman.wifiportalguard

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/** Hourly backup re-check; the instant guard is the ContentObserver in [Fixer]. */
object Scheduler {

    private const val INTERVAL_MS = 60 * 60 * 1000L
    private const val JOB_ID = 0x5749
    private const val ALARM_REQUEST = 0x5749

    fun schedule(context: Context) {
        scheduleAlarm(context)
        scheduleJob(context)
    }

    private fun scheduleAlarm(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, ALARM_REQUEST, Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + INTERVAL_MS, pi
        )
    }

    private fun scheduleJob(context: Context) {
        val js = context.getSystemService(JobScheduler::class.java) ?: return
        if (js.getPendingJob(JOB_ID) != null) return
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, PeriodicJobService::class.java))
            .setPeriodic(INTERVAL_MS)
            .setPersisted(true)
            .build()
        js.schedule(job)
    }
}
