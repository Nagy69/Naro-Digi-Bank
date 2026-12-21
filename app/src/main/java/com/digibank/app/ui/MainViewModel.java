package com.digibank.app.ui;

import android.app.Application;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.digibank.app.Config;
import com.digibank.app.command.CityCommand;
import com.digibank.app.command.CommandFactory;
import com.digibank.app.command.EmergencyOverrideCommand;
import com.digibank.app.command.PayCommand;
import com.digibank.app.command.ToggleStreetlightCommand;
import com.digibank.app.command.UnlockChargerCommand;
import com.digibank.app.data.db.LedgerEntity;
import com.digibank.app.data.db.QueuedEntity;
import androidx.lifecycle.LiveData;
import com.digibank.app.data.db.UserEntity;
import com.digibank.app.data.net.Models;
import com.digibank.app.security.Role;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.Notifier;
import com.digibank.app.util.Validator;
import com.digibank.app.wallet.CryptoWalletAdapter;
import com.digibank.app.workflow.AppContainer;
import com.digibank.app.workflow.DispatchResult;

import java.io.File;
import java.io.FileWriter;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** MVVM view-model for the dashboard + emergency screens. All I/O runs on the shared background pool. */
public class MainViewModel extends AndroidViewModel {
    private final AppContainer c;
    private final SecurityGateway gw = SecurityGateway.get();
    private final ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor();
    private boolean polling, wasThrottled;

    public final MutableLiveData<String> message = new MutableLiveData<>("");
    public final MutableLiveData<String> session = new MutableLiveData<>("Not signed in");
    public final MutableLiveData<String> grid = new MutableLiveData<>("Grid: -");
    public final LiveData<Long> balance;
    public final LiveData<List<LedgerEntity>> activity;

    public MainViewModel(@NonNull Application app) {
        super(app);
        c = AppContainer.get(app);
        String me = gw.hasSession() ? gw.userId() : "";
        balance = c.db.ledgerDao().balance(me);
        activity = c.db.ledgerDao().recent(me);
        c.io.execute(() -> {
            try { c.ensureEnrolled(); } catch (Exception e) { message.postValue("Enrollment pending (is MockCityController running?): " + e.getMessage()); }
        });
        registerQueueSync();
    }

    public CryptoWalletAdapter wallet() { return c.wallet; }

    /** Called after a successful sign-in: flush any queued commands. */
    public void onSignedIn() { c.io.execute(this::drainQueue); }

    // ---- actions ----------------------------------------------------------------------------------
    private static long toCents(String tryText) { return new BigDecimal(tryText).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact(); }

    /** Add money: converts the chosen currency to TRY through the wallet adapter and credits the ledger. */
    public void topUp(String currency, String amountText) {
        c.io.execute(() -> {
            BigDecimal amt;
            try { amt = new BigDecimal(amountText); } catch (Exception e) { message.postValue("Enter a valid amount."); return; }
            if (amt.signum() <= 0) { message.postValue("Enter an amount above zero."); return; }
            CryptoWalletAdapter.Receipt r = c.wallet.charge(currency, amt);
            if (!r.success) { message.postValue("That funding source declined the amount."); return; }
            long cents = toCents(r.amountTry);
            if (cents > 10_000_000L) { message.postValue("Maximum single top-up is 100,000 TRY."); return; }
            LedgerEntity e = new LedgerEntity();
            e.username = gw.userId(); e.kind = LedgerEntity.TOPUP; e.amountCents = cents;
            e.note = "Added " + amt.stripTrailingZeros().toPlainString() + " " + currency + " (" + r.ref + ")"; e.createdAt = System.currentTimeMillis();
            c.db.ledgerDao().insert(e);
            message.postValue("Added " + r.amountTry + " TRY to your balance.");
        });
    }

    /** Pay for charging: balance is checked first, the CityController must accept the payment, then the ledger is debited. */
    public void pay(String currency, String amountText) {
        c.io.execute(() -> {
            // Pays exactly the charging tariff (same 50.00 TRY the CityController enforces) from the TRY balance.
            BigDecimal amt = new BigDecimal("50.00");
            CryptoWalletAdapter.Receipt r = c.wallet.charge("TRY", amt);
            if (!r.success) { message.postValue("Payment declined."); return; }
            long cents = toCents(r.amountTry);
            if (c.db.ledgerDao().balanceNow(gw.userId()) < cents) { message.postValue("Not enough balance. Tap Add money first."); return; }
            DispatchResult d = c.standard.run(new PayCommand("charger-01", r.amountTry));
            if (d.ok) {
                debit(cents, "Charging payment (" + r.ref + ")");
                Notifier.notify(c.app, 11, "Payment settled", r.amountTry + " TRY for charger-01");
                message.postValue("Paid " + r.amountTry + " TRY. You can now unlock the charger.");
            } else if (d.queued) {
                message.postValue("No connection: the payment is queued and will be charged once it settles.");
            } else report("Payment", d);
        });
    }

    private void debit(long cents, String note) {
        LedgerEntity e = new LedgerEntity();
        e.username = gw.userId(); e.kind = LedgerEntity.CHARGE; e.amountCents = -cents; e.note = note; e.createdAt = System.currentTimeMillis();
        c.db.ledgerDao().insert(e);
    }
    public void unlock() { run("Unlock charger", new UnlockChargerCommand("charger-01"), false); }
    public void toggleLight() { run("Streetlight", new ToggleStreetlightCommand("light-07"), false); }
    public void emergency() { run("Emergency override", new EmergencyOverrideCommand("gate-01"), true); }

    private void run(String label, CityCommand cmd, boolean em) {
        c.io.execute(() -> report(label, (em ? c.emergency : c.standard).run(cmd)));
    }
    private void report(String label, DispatchResult d) {
        message.postValue(label + ": " + d.status + " (" + d.totalMs + " ms" + (d.totalMs > Config.LATENCY_BUDGET_MS ? ", OVER 250 ms budget" : "") + ")");
    }

    // ---- bonus: export users to ./txt with timestamp (ExportWatcher e-mails it) -------------------
    public void exportUsers() {
        c.io.execute(() -> {
            try {
                c.startExportWatcher();
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                File f = new File(c.exportDir, "digibank_users_" + stamp + ".txt");
                try (FileWriter w = new FileWriter(f)) {
                    w.write("DigiBank users export - " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()) + "\n");
                    List<UserEntity> all = c.db.userDao().all();
                    for (UserEntity u : all) w.write(u.id + "," + u.username + "," + u.role + "," + u.fullName + "," + u.email + "\n");
                }
                message.postValue("Exported " + f.getName() + " (watching ./txt for auto e-mail)");
            } catch (Exception e) { message.postValue("Export failed: " + e.getMessage()); }
        });
    }

    // ---- grid telemetry polling (HIGH priority) + smart-meter throttling notification -------------
    public synchronized void startPolling() {
        if (polling) return;
        polling = true;
        poller.scheduleWithFixedDelay(() -> {
            try {
                Models.TelemetryResponse t = c.repo.telemetry();
                grid.postValue("Grid: " + t.grid + "  load=" + t.gridLoad + "%  meter=" + (t.meterThrottled ? "THROTTLED" : "normal")
                        + (t.override ? "  OVERRIDE ACTIVE" : ""));
                if (t.meterThrottled && !wasThrottled) Notifier.notify(c.app, 21, "Smart-meter throttling", "Your utility account is delinquent: supply throttled.");
                wasThrottled = t.meterThrottled;
            } catch (Exception e) { grid.postValue("Grid: unreachable (offline mode, commands will queue)"); }
        }, 0, 3, TimeUnit.SECONDS);
    }

    // ---- offline queue: drain when the network comes back -----------------------------------------
    private void registerQueueSync() {
        ConnectivityManager cm = (ConnectivityManager) getApplication().getSystemService(Context.CONNECTIVITY_SERVICE);
        cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(@NonNull Network n) { c.io.execute(MainViewModel.this::drainQueue); }
        });
    }

    /** Re-verifies (RBAC + geofence) and re-signs each queued intent with a fresh nonce/timestamp. */
    public synchronized void drainQueue() {
        // Hardened: this runs on a background thread, where an uncaught exception would kill the whole app.
        // A bad ("poison") queued item is dropped and reported instead of crashing the sign-in flow.
        try {
            if (!gw.hasSession()) return;
            List<QueuedEntity> items = c.db.queueDao().forUser(gw.userId());
            int done = 0, dropped = 0;
            for (QueuedEntity q : items) {
                try {
                    long payCents = 0;
                    if ("PAY".equals(q.type)) {
                        try { payCents = toCents(q.payload.replaceFirst("^TRY:", "")); } catch (Exception ignored) { }
                        if (c.db.ledgerDao().balanceNow(gw.userId()) < payCents) { c.db.queueDao().delete(q); dropped++; continue; }
                    }
                    DispatchResult d = c.standard.run(CommandFactory.create(q.type, q.target, q.payload));
                    if (d.ok && "PAY".equals(q.type)) debit(payCents, "Charging payment (synced)");
                    if (!d.queued) { c.db.queueDao().delete(q); done++; }   // delivered or permanently refused; otherwise keep it queued
                } catch (Exception bad) {
                    try { c.db.queueDao().delete(q); } catch (Exception ignored) { }
                    dropped++;
                }
            }
            if (!items.isEmpty()) message.postValue("Queue sync: " + done + " processed, " + dropped + " dropped");
        } catch (Throwable t) {
            message.postValue("Queue sync failed: " + t.getClass().getSimpleName());
        }
    }

    @Override protected void onCleared() { poller.shutdownNow(); }
}
