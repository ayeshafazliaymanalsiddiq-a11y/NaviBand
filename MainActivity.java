package id.naviband;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS";
    private static final String[][] CHOICES = {
            {"KIRI", "LURUS", "KANAN"},
            {"SERONG KIRI", "PUTAR BALIK", "SERONG KANAN"},
            {"BUNDARAN", "TIBA", IconStore.IGNORE}};

    private LinearLayout page;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScrollView scroll = new ScrollView(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        page.setPadding(pad, pad, pad, pad);
        scroll.addView(page);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        refresh();
    }

    private void refresh() {
        page.removeAllViews();

        text("Baca notifikasi Maps: " + (canReadNotifications() ? "AKTIF" : "BELUM"), 18);
        text("Kirim notifikasi: " + (canPost() ? "AKTIF" : "BELUM"), 18);

        button("1. Izinkan baca notifikasi", v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button("Terblokir? Buka info aplikasi", v ->
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()))));
        button("2. Izinkan kirim notifikasi", v -> {
            if (Build.VERSION.SDK_INT >= 33 && !canPost()) {
                requestPermissions(new String[]{POST_NOTIFICATIONS}, 1);
            } else {
                Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(intent);
            }
        });
        button("3. Tes ke gelang", v -> {
            if (!canPost()) {
                Toast.makeText(this, "Lakukan langkah 2 dulu", Toast.LENGTH_SHORT).show();
                return;
            }
            Relay.send(this, NavParser.withArrow("KANAN") + " 200 m", "Jl. Percobaan");
        });

        text("Terakhir terbaca dari Maps:", 18);
        text(IconStore.debug(this), 13).setTextIsSelectable(true);
        button("Muat ulang", v -> refresh());

        text("Ajari arah panah (cukup sekali per gambar)", 18);
        JSONArray icons = IconStore.load(this);
        if (icons.length() == 0) text("Belum ada. Gambar panah muncul setelah navigasi pertama.", 14);
        for (int i = 0; i < icons.length(); i++) {
            showIcon(i, icons.optJSONObject(i));
        }
        if (icons.length() > 0) {
            button("Lupakan semua panah", v -> {
                IconStore.clear(this);
                refresh();
            });
        }
    }

    private void showIcon(int index, JSONObject icon) {
        byte[] png = Base64.decode(icon.optString("p"), Base64.DEFAULT);
        ImageView image = new ImageView(this);
        image.setImageBitmap(BitmapFactory.decodeByteArray(png, 0, png.length));
        image.setBackgroundColor(0xFF808080); // abu-abu agar panah putih maupun hitam terlihat
        page.addView(image, new LinearLayout.LayoutParams(dp(72), dp(72)));

        String label = icon.optString("l");
        text(label.isEmpty() ? "Belum diajari" : "Arah: " + label, 16);

        for (String[] row : CHOICES) {
            LinearLayout line = new LinearLayout(this);
            for (String choice : row) {
                Button b = new Button(this);
                b.setText(choice);
                b.setTextSize(12);
                b.setOnClickListener(v -> {
                    IconStore.setLabel(this, index, choice);
                    refresh();
                });
                line.addView(b, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            page.addView(line);
        }
    }

    private boolean canReadNotifications() {
        String enabled = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return enabled != null && enabled.contains(getPackageName() + "/");
    }

    private boolean canPost() {
        return Build.VERSION.SDK_INT < 33
                || checkSelfPermission(POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setPadding(0, dp(8), 0, dp(4));
        page.addView(view);
        return view;
    }

    private void button(String label, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(action);
        page.addView(b);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
