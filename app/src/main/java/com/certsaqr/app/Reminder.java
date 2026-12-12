package com.certsaqr.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import org.json.JSONArray;

/** Once a day, shows how many certificates are expired or expire within 30 days. */
public class Reminder extends BroadcastReceiver {
    private static final long DAY = 86400000L;

    static void schedule(Context c) {
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Reminder.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + DAY, DAY, p);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            schedule(c);
            return;
        }
        int due = 0;
        try {
            JSONArray dates = new JSONArray(c.getSharedPreferences("certs", Context.MODE_PRIVATE)
                    .getString("list", "[]"));
            for (int i = 0; i < dates.length(); i++) {
                if (dates.getLong(i) - System.currentTimeMillis() <= 30 * DAY) due++;
            }
        } catch (org.json.JSONException e) {
            return;
        }
        if (due == 0) return;

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("expiry", "Expiry alerts",
                    NotificationManager.IMPORTANCE_DEFAULT));
            b = new Notification.Builder(c, "expiry");
        } else {
            b = new Notification.Builder(c);
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        nm.notify(1, b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Certificates need attention")
                .setContentText(due + " expired or expiring within 30 days")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}
