package com.digibank.app.util;

import android.content.Context;
import android.os.FileObserver;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;

/**
 * OBSERVER pattern with Android FileObserver (bonus): watches the ./txt export directory and, the moment a
 * .txt file is finished (CLOSE_WRITE), e-mails it in real time.
 */
public class ExportWatcher extends FileObserver {
    private final File dir;
    private final ExecutorService io;
    private final Context ctx;

    @SuppressWarnings("deprecation")
    public ExportWatcher(File dir, ExecutorService io, Context ctx) {
        super(dir.getAbsolutePath(), FileObserver.CLOSE_WRITE | FileObserver.MOVED_TO);
        this.dir = dir; this.io = io; this.ctx = ctx;
    }

    @Override public void onEvent(int event, String path) {
        if (path == null || !path.endsWith(".txt")) return;
        final File f = new File(dir, path);
        io.execute(() -> {
            String when = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            try {
                MailSender.send(f);
                Telemetry.get().lastStatus.postValue("e-mailed " + f.getName() + " @ " + when);
                Notifier.notify(ctx, 31, "DigiBank export e-mailed", f.getName() + " @ " + when);
            } catch (Exception e) {
                Telemetry.get().lastStatus.postValue("e-mail FAILED: " + e.getClass().getSimpleName());
            }
        });
    }
}
