package com.digibank.app.workflow;

import android.location.Location;

import com.digibank.app.Config;
import com.digibank.app.command.CityCommand;
import com.digibank.app.command.SignedCommand;
import com.digibank.app.data.db.AuditLogger;
import com.digibank.app.data.db.QueueDao;
import com.digibank.app.data.db.QueuedEntity;
import com.digibank.app.data.net.CityRepository;
import com.digibank.app.security.KeystoreHmac;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.Telemetry;
import com.digibank.app.util.Validator;

import java.io.IOException;
import java.util.UUID;

/**
 * TEMPLATE METHOD pattern (#5). run() fixes the order of the mobile verification pipeline:
 *   authenticateUser() -> verifyGeolocation() -> signCommand() -> dispatchAndLog()
 * Subclasses customise individual steps (resident vs emergency) but cannot reorder or skip them.
 */
public abstract class VerificationWorkflow {
    protected final SecurityGateway gateway = SecurityGateway.get();
    protected final CityRepository repo;
    protected final AuditLogger audit;
    protected final QueueDao queue;
    protected final LocationSource location;

    protected VerificationWorkflow(CityRepository repo, AuditLogger audit, QueueDao queue, LocationSource location) {
        this.repo = repo; this.audit = audit; this.queue = queue; this.location = location;
    }

    /** The template method. final => cannot be overridden or re-ordered. */
    public final DispatchResult run(CityCommand cmd) {
        long t0 = System.nanoTime();
        DispatchResult r;
        try {
            if (!Validator.target(cmd.target()) || !Validator.payload(cmd.payload())) throw new SecurityException("invalid input rejected");
            authenticateUser(cmd);
            verifyGeolocation(cmd);
            SignedCommand sc = signCommand(cmd);
            r = dispatchAndLog(cmd, sc);
        } catch (SecurityException e) {
            r = new DispatchResult(false, 403, "DENIED_LOCAL: " + e.getMessage());
        } catch (Exception e) {
            r = new DispatchResult(false, 0, "ERROR: " + e.getClass().getSimpleName());
        }
        long pre = (System.nanoTime() - t0) / 1_000_000;
        String user = gateway.userId() == null ? "anonymous" : gateway.userId();
        audit.append(user, cmd.type(), cmd.target(), r.nonce, r.status, pre);       // Room write is inside the measured time
        r.totalMs = (System.nanoTime() - t0) / 1_000_000;
        Telemetry.get().record(r.totalMs, r.status);
        if (r.status.equals("REPLAY") || r.status.equals("BAD_SIGNATURE") || r.status.equals("STALE")) {
            Telemetry.get().intrusion(r.status + " on " + cmd.type());
        }
        return r;
    }

    // ---- steps a subclass must define -------------------------------------------------------------
    protected abstract void authenticateUser(CityCommand cmd);
    protected abstract boolean isEmergency();

    // ---- steps with a default implementation -----------------------------------------------------
    /** Rejects the command unless the device is inside the geofence of the target (when the command needs it). */
    protected void verifyGeolocation(CityCommand cmd) throws Exception {
        if (!cmd.needsProximity()) return;
        Location l = location.current();
        if (l == null) throw new SecurityException("no GPS fix");
        float[] d = new float[1];
        Location.distanceBetween(l.getLatitude(), l.getLongitude(), Config.CHARGER_LAT, Config.CHARGER_LON, d);
        if (d[0] > Config.GEOFENCE_RADIUS_M) throw new SecurityException("outside geofence (" + Math.round(d[0]) + " m)");
    }

    /** HMAC-SHA256 (Android Keystore) over type|target|payload|user|role|device|nonce|timestamp. */
    protected SignedCommand signCommand(CityCommand cmd) throws Exception {
        SignedCommand sc = new SignedCommand();
        sc.type = cmd.type(); sc.target = cmd.target(); sc.payload = cmd.payload();
        sc.userId = gateway.userId(); sc.role = gateway.role().name(); sc.deviceId = gateway.deviceId();
        sc.nonce = UUID.randomUUID().toString();            // replay protection (single use)
        sc.timestamp = System.currentTimeMillis();           // replay protection (freshness window)
        sc.signature = KeystoreHmac.sign(sc.canonical());
        return sc;
    }

    protected int maxAttempts() { return 1; }

    protected DispatchResult dispatchAndLog(CityCommand cmd, SignedCommand sc) throws Exception {
        DispatchResult r = null;
        for (int i = 0; i < maxAttempts() && r == null; i++) {
            try {
                r = repo.send(sc, isEmergency());
            } catch (IOException e) {
                if (i < maxAttempts() - 1) sc = signCommand(cmd);   // a retry needs a FRESH nonce, never the old one
            }
        }
        if (r == null) {
            r = new DispatchResult(false, 0, "OFFLINE");
            if (!isEmergency()) {                                  // resident commands queue safely in Room
                QueuedEntity q = new QueuedEntity();
                q.type = cmd.type(); q.target = cmd.target(); q.payload = cmd.payload();
                q.userId = gateway.userId(); q.createdAt = System.currentTimeMillis();
                queue.insert(q);
                r.status = "QUEUED_OFFLINE"; r.queued = true;
            }
        }
        r.nonce = sc.nonce;
        return r;
    }
}
