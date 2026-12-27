package id.naviband;

import android.app.Notification;
import android.content.ComponentName;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RemoteViews;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Membaca notifikasi navigasi Google Maps lalu meneruskannya ke gelang. */
public class NavListener extends NotificationListenerService {
    private static final String MAPS = "com.google.android.apps.maps";

    private final NavParser.Throttle throttle = new NavParser.Throttle();
    private String navKey;

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !MAPS.equals(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        // Notifikasi navigasi bersifat "ongoing" (tidak bisa digeser).
        if ((n.flags & Notification.FLAG_ONGOING_EVENT) == 0) return;
        try {
            handle(sbn.getKey(), n);
        } catch (Exception e) {
            IconStore.setDebug(this, "Gagal membaca notifikasi: " + e);
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null && sbn.getKey().equals(navKey)) {
            navKey = null;
            throttle.reset();
            Relay.cancel(this);
        }
    }

    @Override
    public void onListenerDisconnected() {
        requestRebind(new ComponentName(this, NavListener.class));
    }

    private void handle(String key, Notification n) {
        List<String> lines = new ArrayList<>();
        Bundle extras = n.extras;
        String[] keys = {Notification.EXTRA_TITLE, Notification.EXTRA_TEXT,
                Notification.EXTRA_BIG_TEXT, "android.shortCriticalText"};
        for (String k : keys) {
            CharSequence value = extras.getCharSequence(k);
            if (value != null) lines.add(value.toString());
        }
        NavParser.Nav nav = NavParser.parse(lines);

        Drawable icon = null;
        Icon large = n.getLargeIcon();
        if (large != null) icon = large.loadDrawable(this);

        // Sebagian versi Maps menaruh teks di tampilan khusus, bukan di "extras".
        List<String> viewLines = new ArrayList<>();
        if (nav.meters < 0 || icon == null) {
            View root = inflate(n);
            if (root != null) {
                List<Drawable> images = new ArrayList<>();
                collect(root, viewLines, images);
                NavParser.Nav fromView = NavParser.parse(viewLines);
                if (nav.meters < 0 && (fromView.meters >= 0 || nav.instruction.isEmpty())) {
                    nav = fromView;
                }
                if (icon == null) icon = largest(images);
            }
        }

        // Abaikan notifikasi Maps lain (unduhan peta, berbagi lokasi, dan sebagainya).
        boolean isNavigation = "navigation".equals(n.category);
        if (!isNavigation && nav.meters < 0) return;
        if (nav.meters < 0 && nav.instruction.isEmpty()) return;
        navKey = key;

        // Arah: utamakan ikon panah yang sudah diajarkan, kalau belum ada pakai teks.
        String signature = "";
        String direction = "";
        if (icon != null) {
            try {
                String[] match = IconStore.matchOrRemember(this, icon);
                if (match != null) {
                    signature = match[0];
                    if (!match[1].equals(IconStore.IGNORE)) direction = match[1];
                }
            } catch (RuntimeException e) {
                // Ikon tidak bisa digambar: teksnya tetap dikirim.
            }
        }
        if (direction.isEmpty()) direction = NavParser.directionFromText(nav.instruction);

        String title = (NavParser.withArrow(direction) + " " + nav.distance).trim();
        if (title.isEmpty()) title = "Navigasi";
        String body = nav.instruction.isEmpty() ? "Google Maps" : nav.instruction;

        IconStore.setDebug(this, "Extras: " + lines + "\nTampilan: " + viewLines
                + "\nDikirim: " + title + " | " + body);

        if (throttle.shouldSend(nav.instruction + "|" + signature + "|" + direction, nav.meters)) {
            Relay.send(this, title, body);
        }
    }

    @SuppressWarnings("deprecation")
    private View inflate(Notification n) {
        RemoteViews views = n.bigContentView != null ? n.bigContentView : n.contentView;
        if (views == null) return null;
        try {
            return views.apply(getApplicationContext(), null);
        } catch (Exception e) {
            return null;
        }
    }

    private static void collect(View v, List<String> texts, List<Drawable> images) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof TextView) {
            CharSequence text = ((TextView) v).getText();
            if (text != null && text.length() > 0) texts.add(text.toString());
        } else if (v instanceof ImageView) {
            Drawable d = ((ImageView) v).getDrawable();
            if (d != null) images.add(d);
        } else if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), texts, images);
            }
        }
    }

    private static Drawable largest(List<Drawable> images) {
        Drawable best = null;
        int area = 0;
        for (Drawable d : images) {
            int a = d.getIntrinsicWidth() * d.getIntrinsicHeight();
            if (a > area) {
                best = d;
                area = a;
            }
        }
        return best;
    }
}
