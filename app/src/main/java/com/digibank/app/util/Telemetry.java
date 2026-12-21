package com.digibank.app.util;

import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** OBSERVER pattern (#4): UI observes these LiveData objects; workflows publish into them from background threads. */
public final class Telemetry {
    private static final Telemetry I = new Telemetry();
    public static Telemetry get() { return I; }

    public final MutableLiveData<Long> lastLatencyMs = new MutableLiveData<>(0L);
    public final MutableLiveData<String> lastStatus = new MutableLiveData<>("idle");
    public final MutableLiveData<Integer> intrusionAlerts = new MutableLiveData<>(0);
    public final MutableLiveData<String> lastAlert = new MutableLiveData<>("none");
    public final MutableLiveData<Long> p95Ms = new MutableLiveData<>(0L);

    private final AtomicInteger alerts = new AtomicInteger();
    private final List<Long> samples = Collections.synchronizedList(new ArrayList<Long>());

    private Telemetry() {}

    public void record(long ms, String status) {
        samples.add(ms);
        lastLatencyMs.postValue(ms);
        lastStatus.postValue(status);
        p95Ms.postValue(percentile(new ArrayList<>(samples), 95));
    }

    /** Called when the server rejects a command as a replay / forged / stale message. */
    public void intrusion(String what) {
        intrusionAlerts.postValue(alerts.incrementAndGet());
        lastAlert.postValue(what);
    }

    public static long percentile(List<Long> values, int p) {
        if (values.isEmpty()) return 0;
        Collections.sort(values);
        int idx = (int) Math.ceil(p / 100.0 * values.size()) - 1;
        return values.get(Math.max(0, Math.min(idx, values.size() - 1)));
    }
}
