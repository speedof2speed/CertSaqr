package com.reminderyourfuture.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

private const val FIRE = "com.reminderyourfuture.app.FIRE"

private fun alarmIntent(context: Context, id: Int) = PendingIntent.getBroadcast(
    context, id, Intent(context, AlarmReceiver::class.java).setAction(FIRE).putExtra("id", id),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
)

fun canBeExact(context: Context) =
    Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

fun cancelAlarm(context: Context, id: Int) =
    context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, id))

fun setAlarm(context: Context, r: Reminder) {
    if (r.done) return cancelAlarm(context, r.id)
    val manager = context.getSystemService(AlarmManager::class.java)
    if (canBeExact(context)) {
        manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.dueMillis(), alarmIntent(context, r.id))
    } else {
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.dueMillis(), alarmIntent(context, r.id))
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        if (intent.action != FIRE) {
            // Phone restarted, clock changed or app updated: set every alarm again
            store.all().forEach { setAlarm(context, it) }
            return
        }
        val r = store.find(intent.getIntExtra("id", 0)) ?: return
        if (r.done) return
        show(context, r)
        val next = r.next()
        val updated = if (next == null) r.copy(done = true) else r.copy(due = next)
        store.put(updated)
        setAlarm(context, updated)
    }

    private fun show(context: Context, r: Reminder) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("reminders", "Reminders", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(r.id, Notification.Builder(context, "reminders")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(r.title)
            .setContentText(r.note.ifEmpty { "Reminder" })
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}
