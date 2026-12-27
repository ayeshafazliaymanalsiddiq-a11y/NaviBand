package id.naviband;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

/** Membuat notifikasi biasa yang akan diteruskan Mi Fitness ke gelang. */
final class Relay {
    private static final String CHANNEL = "gelang";
    private static int lastId = 0;

    private Relay() {
    }

    static void send(Context context, String title, String text) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, "Kirim ke gelang", NotificationManager.IMPORTANCE_DEFAULT);
        // HP tetap diam; yang bergetar cukup gelangnya.
        channel.setSound(null, null);
        channel.enableVibration(false);
        manager.createNotificationChannel(channel);

        // ID selalu baru supaya gelang menganggapnya pesan baru, lalu yang lama dihapus.
        int id = (lastId % 1000) + 1;
        Notification notification = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_directions)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .build();
        manager.notify(id, notification);
        if (lastId != 0) manager.cancel(lastId);
        lastId = id;
    }

    static void cancel(Context context) {
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        manager.cancelAll();
    }
}
