package com.digibank.app.security;

import android.content.Context;
import android.content.SharedPreferences;

import com.digibank.app.Config;

import java.util.UUID;

/**
 * SINGLETON (Design pattern #1): the single choke point for session state, RBAC decisions and
 * the biometric "freshness" window.
 */
public final class SecurityGateway {
    private static final SecurityGateway INSTANCE = new SecurityGateway();
    public static SecurityGateway get() { return INSTANCE; }

    private volatile String userId;
    private volatile Role role;
    private volatile long biometricAtMs;
    private volatile String deviceId = "unknown";

    private SecurityGateway() {}

    /** Loads (or creates) a stable random device id. */
    public synchronized void init(Context appCtx) {
        SharedPreferences p = appCtx.getSharedPreferences("gateway", Context.MODE_PRIVATE);
        String id = p.getString("deviceId", null);
        if (id == null) { id = "dev-" + UUID.randomUUID().toString().substring(0, 12); p.edit().putString("deviceId", id).apply(); }
        deviceId = id;
    }

    public String deviceId() { return deviceId; }

    public void startSession(String user, Role r) { userId = user; role = r; biometricAtMs = 0; }
    public void endSession() { userId = null; role = null; biometricAtMs = 0; }
    public boolean hasSession() { return userId != null && role != null; }
    public String userId() { return userId; }
    public Role role() { return role; }

    /** RBAC check: throws SecurityException (caught by the workflow and audited as DENIED_LOCAL). */
    public void require(Permission p) {
        if (!hasSession()) throw new SecurityException("not signed in");
        if (!role.allows(p)) throw new SecurityException("role " + role + " lacks " + p);
    }

    public void markBiometricVerified() { biometricAtMs = System.currentTimeMillis(); }
    public boolean biometricFresh() { return biometricAtMs != 0 && System.currentTimeMillis() - biometricAtMs <= Config.BIOMETRIC_VALID_MS; }
}
