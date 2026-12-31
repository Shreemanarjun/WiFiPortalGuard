package dev.shreeman.wifiportalguard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Posts (or clears) a notification when the connected Wi-Fi needs attention. */
object Notifier {

    private const val CHANNEL = "wifi_status"
    private const val NOTIFICATION_ID = 0x5749

    fun update(context: Context, verifyState: Int, ssid: String?) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val needsAttention = verifyState == ConnectivityVerifier.STATE_PORTAL ||
            verifyState == ConnectivityVerifier.STATE_NO_INTERNET
        if (!needsAttention) {
            nm.cancel(NOTIFICATION_ID)
            return
        }
        if (context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL, context.getString(R.string.notif_channel),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        val name = if (ssid.isNullOrEmpty()) context.getString(R.string.unknown_network) else ssid
        val text = if (verifyState == ConnectivityVerifier.STATE_PORTAL) {
            context.getString(R.string.notif_portal, name)
        } else {
            context.getString(R.string.notif_no_internet, name)
        }
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            context, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_wifi)
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
    }
}
