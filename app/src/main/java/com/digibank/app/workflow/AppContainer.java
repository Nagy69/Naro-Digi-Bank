package com.digibank.app.workflow;

import android.content.Context;
import android.util.Base64;

import com.digibank.app.data.db.AppDatabase;
import com.digibank.app.data.db.AuditLogger;
import com.digibank.app.data.net.CityRepository;
import com.digibank.app.data.net.Models;
import com.digibank.app.security.KeystoreHmac;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.ExportWatcher;
import com.digibank.app.wallet.CryptoWalletAdapter;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tiny manual dependency container (keeps the project free of DI frameworks). */
public final class AppContainer {
    private static volatile AppContainer I;
    public static AppContainer get(Context ctx) {
        if (I == null) { synchronized (AppContainer.class) { if (I == null) I = new AppContainer(ctx.getApplicationContext()); } }
        return I;
    }

    public final Context app;
    public final AppDatabase db;
    public final AuditLogger audit;
    public final CityRepository repo = new CityRepository();
    public final LocationSource location;
    public final StandardWorkflow standard;
    public final EmergencyWorkflow emergency;
    public final EmergencyWorkflow emergencyHarness;
    public final CryptoWalletAdapter wallet = new CryptoWalletAdapter();
    /** Shared background pool: network + DB work never touches the main thread. */
    public final ExecutorService io = Executors.newFixedThreadPool(8);
    public final File exportDir;
    private ExportWatcher watcher;   // strong reference: FileObserver stops if garbage-collected

    private AppContainer(Context ctx) {
        app = ctx;
        SecurityGateway.get().init(ctx);
        db = AppDatabase.get(ctx);
        audit = new AuditLogger(db.auditDao());
        location = new LocationSource(ctx);
        standard = new StandardWorkflow(repo, audit, db.queueDao(), location);
        emergency = new EmergencyWorkflow(repo, audit, db.queueDao(), location, false);
        emergencyHarness = new EmergencyWorkflow(repo, audit, db.queueDao(), location, true);
        exportDir = new File(ctx.getFilesDir(), "txt");
        //noinspection ResultOfMethodCallIgnored
        exportDir.mkdirs();
    }

    public synchronized void startExportWatcher() {
        if (watcher == null) { watcher = new ExportWatcher(exportDir, io, app); watcher.startWatching(); }
    }

    /** Provisions the per-device HMAC key from the CityController once (call on a background thread). */
    public void ensureEnrolled() throws Exception {
        if (KeystoreHmac.hasKey()) return;
        Models.EnrollResponse r = repo.enroll(SecurityGateway.get().deviceId());
        KeystoreHmac.importKey(Base64.decode(r.secret, Base64.DEFAULT));
    }
}
