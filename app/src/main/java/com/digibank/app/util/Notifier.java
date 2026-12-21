package com.digibank.app.util;

import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/** Local notifications: smart-meter throttling, payment results, security alerts. */
public final class Notifier {
    private static final String CH = "digibank_alerts";
    private Notifier() {}

    @SuppressLint("MissingPermission")  // POST_NOTIFICATIONS is requested at runtime in MainActivity
    public static void notify(Context ctx, int id, String title, String text) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CH, "DigiBank alerts", NotificationManager.IMPORTANCE_HIGH));
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CH)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title).setContentText(text).setAutoCancel(true);
        try { NotificationManagerCompat.from(ctx).notify(id, b.build()); } catch (SecurityException ignored) { }
    }
}
