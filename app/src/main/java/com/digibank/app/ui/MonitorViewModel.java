package com.digibank.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.digibank.app.command.CityCommand;
import com.digibank.app.command.EmergencyOverrideCommand;
import com.digibank.app.command.ToggleStreetlightCommand;
import com.digibank.app.data.db.AuditEntity;
import com.digibank.app.data.net.NetworkSimulator;
import com.digibank.app.util.Telemetry;
import com.digibank.app.workflow.AppContainer;
import com.digibank.app.workflow.DispatchResult;
import com.digibank.app.workflow.VerificationWorkflow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Drives the Live Security Monitor: audit feed, hash-chain check, and the latency/availability stress test. */
public class MonitorViewModel extends AndroidViewModel {
    private final AppContainer c;
    public final LiveData<List<AuditEntity>> audit;
    public final MutableLiveData<String> result = new MutableLiveData<>("");

    public MonitorViewModel(@NonNull Application app) {
        super(app);
        c = AppContainer.get(app);
        audit = c.db.auditDao().recent();
    }

    public void verifyChain() {
        c.io.execute(() -> {
            long bad = c.audit.verifyChain();
            result.postValue(bad == -1 ? "Audit hash chain: INTACT" : "Audit hash chain: BROKEN at row " + bad);
        });
    }

    /**
     * Fires N commands from `concurrency` threads under a network profile and reports p50/p95/max latency,
     * server-ACK rate and how many were durably queued. Sign in as MUNICIPAL_STAFF (actuation) or
     * EMERGENCY_RESPONDER (emergency) first.
     */
    public void stress(NetworkSimulator.Profile profile, boolean emergency, int n, int concurrency) {
        NetworkSimulator.set(profile);
        result.postValue("Running " + n + " requests, " + concurrency + " threads, profile " + profile + " ...");
        new Thread(() -> {
            ExecutorService pool = Executors.newFixedThreadPool(concurrency);
            final List<Long> lat = Collections.synchronizedList(new ArrayList<Long>());
            final AtomicInteger ok = new AtomicInteger(), queued = new AtomicInteger();
            final VerificationWorkflow wf = emergency ? c.emergencyHarness : c.standard;
            for (int i = 0; i < n; i++) {
                pool.execute(() -> {
                    CityCommand cmd = emergency ? new EmergencyOverrideCommand("gate-01") : new ToggleStreetlightCommand("light-07");
                    DispatchResult d = wf.run(cmd);
                    lat.add(d.totalMs);
                    if (d.ok) ok.incrementAndGet();
                    if (d.queued) queued.incrementAndGet();
                });
            }
            pool.shutdown();
            try { pool.awaitTermination(120, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
            NetworkSimulator.set(NetworkSimulator.Profile.NONE);

            List<Long> copy = new ArrayList<>(lat);
            long p50 = Telemetry.percentile(copy, 50), p95 = Telemetry.percentile(copy, 95);
            long max = copy.isEmpty() ? 0 : Collections.max(copy);
            double succ = 100.0 * ok.get() / n;
            String s = String.format(Locale.US, "%s | %s | n=%d  p50=%d ms  p95=%d ms (%s)  max=%d ms  server-ACK=%.1f%%  queued=%d",
                    emergency ? "EMERGENCY" : "ACTUATION", profile, n, p50, p95, p95 <= 250 ? "PASS <=250" : "FAIL >250", max, succ, queued.get());
            if (emergency) s += String.format(Locale.US, "  | availability >= 99.5%%: %s", succ >= 99.5 ? "PASS" : "FAIL");
            result.postValue(s);
        }, "stress").start();
    }
}
