package com.certsaqr.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray

/** Once a day, shows how many certificates are expired or expire within 30 days. */
class Reminder : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            schedule(context)
            return
        }
        val saved = context.getSharedPreferences("certs", Context.MODE_PRIVATE).getString("list", "[]") ?: "[]"
        val dates = JSONArray(saved)
        val due = (0 until dates.length()).count { dates.getLong(it) - System.currentTimeMillis() <= 30 * DAY }
        if (due == 0) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("expiry", "Expiry alerts", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(1, Notification.Builder(context, "expiry")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Certificates need attention")
            .setContentText("$due expired or expiring within 30 days")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }

    companion object {
        private const val DAY = 86_400_000L

        fun schedule(context: Context) {
            val pending = PendingIntent.getBroadcast(context, 0, Intent(context, Reminder::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            context.getSystemService(AlarmManager::class.java)
                .setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + DAY, DAY, pending)
        }
    }
}
