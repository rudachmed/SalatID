package id.salah;

import android.app.*;
import android.content.*;
import java.util.Calendar;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if ("SALAT".equals(i.getAction())) {
            String n = i.getStringExtra("name");
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("salat", "Waktu salat",
                    NotificationManager.IMPORTANCE_HIGH));
            nm.notify(1, new Notification.Builder(c, "salat")
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("Waktu " + n.substring(0, 1).toUpperCase() + n.substring(1))
                    .setContentText(Jadwal.prefs(c).getString("name", ""))
                    .setAutoCancel(true).build());
        }
        Jadwal.schedule(c);

        // Refresh the cache when fewer than 7 days remain
        Calendar week = Calendar.getInstance();
        week.add(Calendar.DATE, 7);
        String city = Jadwal.prefs(c).getString("city", null);
        if (city != null && Jadwal.day(c, week) == null) {
            PendingResult r = goAsync();
            new Thread(() -> {
                try { Jadwal.sync(c, city); } catch (Exception ignored) { }
                r.finish();
            }).start();
        }
    }
}
