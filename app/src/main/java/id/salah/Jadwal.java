package id.salah;

import android.app.*;
import android.content.*;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Sync, cache and alarm scheduling. Data: api.myquran.com (sourced from Kemenag Bimas Islam). */
class Jadwal {
    static final String BASE = "https://api.myquran.com/v3/sholat/";
    static final String[] KEYS = {"subuh", "dzuhur", "ashar", "maghrib", "isya"};

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("jadwal", Context.MODE_PRIVATE); }

    static String date(String pattern, Calendar cal) {
        return new SimpleDateFormat(pattern, Locale.US).format(cal.getTime());
    }

    static JSONObject get(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(8000);
        try (BufferedReader r = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"))) {
            StringBuilder s = new StringBuilder();
            for (String line; (line = r.readLine()) != null; ) s.append(line);
            return new JSONObject(s.toString());
        } finally { h.disconnect(); }
    }

    /** Downloads this month and next month for the first matching kab/kota. */
    static void sync(Context c, String city) throws Exception {
        JSONArray found = get(BASE + "kabkota/cari/" + Uri.encode(city)).getJSONArray("data");
        JSONObject pick = found.getJSONObject(0);
        for (int i = 0; i < found.length(); i++) {
            JSONObject o = found.getJSONObject(i);
            String n = o.optString("lokasi", o.optString("kabko"));
            if (n.equalsIgnoreCase(city) || n.equalsIgnoreCase("KOTA " + city)) { pick = o; break; }
        }
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        JSONObject days = new JSONObject();
        for (int m = 0; m < 2; m++, cal.add(Calendar.MONTH, 1)) {
            try {
                JSONObject j = get(BASE + "jadwal/" + pick.getString("id") + "/" + date("yyyy-MM", cal))
                        .getJSONObject("data").getJSONObject("jadwal");
                for (Iterator<String> it = j.keys(); it.hasNext(); ) {
                    String d = it.next();
                    days.put(d, j.getJSONObject(d));
                }
            } catch (Exception e) { if (m == 0) throw e; } // next month is optional
        }
        if (days.length() == 0) throw new IOException("Jadwal kosong");
        prefs(c).edit().putString("city", city)
                .putString("name", pick.optString("lokasi", pick.optString("kabko", city)))
                .putString("days", days.toString()).apply();
        schedule(c);
    }

    static JSONObject day(Context c, Calendar cal) {
        try {
            return new JSONObject(prefs(c).getString("days", "{}")).optJSONObject(date("yyyy-MM-dd", cal));
        } catch (JSONException e) { return null; }
    }

    /** Sets one alarm for the next prayer; the receiver then sets the following one. */
    static void schedule(Context c) {
        Calendar now = Calendar.getInstance();
        for (int add = 0; add < 2; add++) {
            Calendar d = (Calendar) now.clone();
            d.add(Calendar.DATE, add);
            JSONObject o = day(c, d);
            if (o == null) continue;
            for (String k : KEYS) {
                String[] t = o.optString(k).split(":");
                if (t.length < 2) continue;
                Calendar at = (Calendar) d.clone();
                at.set(Calendar.HOUR_OF_DAY, Integer.parseInt(t[0]));
                at.set(Calendar.MINUTE, Integer.parseInt(t[1]));
                at.set(Calendar.SECOND, 0);
                at.set(Calendar.MILLISECOND, 0);
                if (!at.after(now)) continue;
                Intent i = new Intent(c, AlarmReceiver.class).setAction("SALAT").putExtra("name", k);
                PendingIntent p = PendingIntent.getBroadcast(c, 0, i,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                PendingIntent open = PendingIntent.getActivity(c, 0,
                        new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                c.getSystemService(AlarmManager.class).setAlarmClock(
                        new AlarmManager.AlarmClockInfo(at.getTimeInMillis(), open), p);
                return;
            }
        }
    }
}
