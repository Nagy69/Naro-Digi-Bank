package com.digibank.app.util;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/**
 * DEBUG-BUILD ONLY diagnostic: if the main thread does not answer a ping for 3 s, the stack it is stuck in
 * is written to Logcat (tag NaroWatchdog). Used to locate ANR/freezes during emulator testing.
 */
public final class MainThreadWatchdog {
    private static boolean started;
    private MainThreadWatchdog() {}

    public static synchronized void start() {
        if (started) return;
        started = true;
        final Handler main = new Handler(Looper.getMainLooper());
        final long[] lastAck = { System.currentTimeMillis() };
        Thread t = new Thread(() -> {
            boolean reported = false;
            while (true) {
                main.post(() -> lastAck[0] = System.currentTimeMillis());
                try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
                long stalled = System.currentTimeMillis() - lastAck[0];
                if (stalled > 3000 && !reported) {
                    reported = true;
                    StringBuilder sb = new StringBuilder("Main thread stalled " + stalled + " ms. Stack:\n");
                    for (StackTraceElement el : Looper.getMainLooper().getThread().getStackTrace()) sb.append("  at ").append(el).append('\n');
                    Log.e("NaroWatchdog", sb.toString());
                } else if (stalled < 1500) reported = false;
            }
        }, "naro-watchdog");
        t.setDaemon(true);
        t.start();
    }
}
