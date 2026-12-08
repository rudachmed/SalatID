package id.salah;

import android.app.Activity;
import android.os.*;
import android.widget.*;
import org.json.JSONObject;
import java.util.Calendar;

public class MainActivity extends Activity {
    private TextView out;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        EditText city = new EditText(this);
        city.setSingleLine();
        city.setHint("Kota / kabupaten");
        city.setText(Jadwal.prefs(this).getString("city", "Surabaya"));
        Button sync = new Button(this);
        sync.setText("Sinkronkan");
        out = new TextView(this);
        out.setTextSize(22);
        root.addView(city);
        root.addView(sync);
        root.addView(out);
        setContentView(root);

        sync.setOnClickListener(v -> {
            String name = city.getText().toString().trim();
            if (name.isEmpty()) return;
            out.setText("Menyinkronkan…");
            new Thread(() -> {
                try {
                    Jadwal.sync(getApplicationContext(), name);
                    runOnUiThread(this::show);
                } catch (Exception e) {
                    runOnUiThread(() -> out.setText("Gagal: " + e.getMessage()));
                }
            }).start();
        });
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override protected void onResume() {
        super.onResume();
        Jadwal.schedule(this);
        show();
    }

    private void show() {
        JSONObject o = Jadwal.day(this, Calendar.getInstance());
        if (o == null) { out.setText("Belum ada jadwal. Tekan Sinkronkan."); return; }
        StringBuilder s = new StringBuilder(Jadwal.prefs(this).getString("name", "") + "\n\n");
        for (String k : Jadwal.KEYS)
            s.append(k.substring(0, 1).toUpperCase()).append(k.substring(1))
             .append("   ").append(o.optString(k)).append('\n');
        out.setText(s);
    }
}
