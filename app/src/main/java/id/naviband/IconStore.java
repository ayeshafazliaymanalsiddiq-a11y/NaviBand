package id.naviband;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;

/** Menyimpan ikon panah yang pernah muncul beserta arah yang diajarkan pengguna. */
final class IconStore {
    static final String IGNORE = "ABAIKAN";
    private static final int SAME_IF_WITHIN = 8; // maksimal bit berbeda
    private static final int MAX_ICONS = 40;

    private IconStore() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("naviband", Context.MODE_PRIVATE);
    }

    static JSONArray load(Context context) {
        try {
            return new JSONArray(prefs(context).getString("icons", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static void save(Context context, JSONArray icons) {
        prefs(context).edit().putString("icons", icons.toString()).apply();
    }

    /** Mengembalikan {tanda, arah}; ikon baru disimpan dengan arah kosong. */
    static String[] matchOrRemember(Context context, Drawable drawable) {
        Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, 64, 64);
        drawable.draw(canvas);
        int[] pixels = new int[64 * 64];
        bitmap.getPixels(pixels, 0, 64, 0, 0, 64, 64);

        String signature = NavParser.signature(pixels);
        if (NavParser.isBlank(signature)) return null;

        JSONArray icons = load(context);
        JSONObject best = null;
        int bestDifference = SAME_IF_WITHIN + 1;
        for (int i = 0; i < icons.length(); i++) {
            JSONObject icon = icons.optJSONObject(i);
            int difference = NavParser.difference(signature, icon.optString("s"));
            if (difference < bestDifference) {
                best = icon;
                bestDifference = difference;
            }
        }
        if (best != null) return new String[]{best.optString("s"), best.optString("l")};

        if (icons.length() < MAX_ICONS) {
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                JSONObject icon = new JSONObject();
                icon.put("s", signature);
                icon.put("l", "");
                icon.put("p", Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP));
                icons.put(icon);
                save(context, icons);
            } catch (JSONException ignored) {
                // Tidak tersimpan; akan dicoba lagi saat ikon ini muncul berikutnya.
            }
        }
        return new String[]{signature, ""};
    }

    static void setLabel(Context context, int index, String label) {
        JSONArray icons = load(context);
        JSONObject icon = icons.optJSONObject(index);
        if (icon == null) return;
        try {
            icon.put("l", label);
            save(context, icons);
        } catch (JSONException ignored) {
            // Label berupa teks biasa, tidak akan gagal.
        }
    }

    static void clear(Context context) {
        prefs(context).edit().remove("icons").apply();
    }

    static void setDebug(Context context, String text) {
        prefs(context).edit().putString("debug", text).apply();
    }

    static String debug(Context context) {
        return prefs(context).getString("debug", "Belum ada. Mulai navigasi di Google Maps.");
    }
}
