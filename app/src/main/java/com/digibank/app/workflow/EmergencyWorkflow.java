package com.digibank.app.workflow;

import com.digibank.app.command.CityCommand;
import com.digibank.app.data.db.AuditLogger;
import com.digibank.app.data.db.QueueDao;
import com.digibank.app.data.net.CityRepository;

/**
 * Emergency override: RBAC + fresh BiometricPrompt result + GPS geofence, sent with X-Priority: HIGH,
 * short timeouts and up to 3 attempts (each with a fresh nonce).
 * 'testHarness' skips ONLY the biometric and GPS checks and exists solely for the Monitor screen's stress test.
 */
public class EmergencyWorkflow extends VerificationWorkflow {
    private final boolean testHarness;
    public EmergencyWorkflow(CityRepository r, AuditLogger a, QueueDao q, LocationSource l, boolean testHarness) {
        super(r, a, q, l); this.testHarness = testHarness;
    }

    @Override protected void authenticateUser(CityCommand cmd) {
        gateway.require(cmd.permission());
        if (!testHarness && !gateway.biometricFresh()) throw new SecurityException("biometric required");
    }
    @Override protected void verifyGeolocation(CityCommand cmd) throws Exception { if (!testHarness) super.verifyGeolocation(cmd); }
    @Override protected boolean isEmergency() { return true; }
    @Override protected int maxAttempts() { return 3; }
}
