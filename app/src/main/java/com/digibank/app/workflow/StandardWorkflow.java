package com.digibank.app.workflow;

import com.digibank.app.command.CityCommand;
import com.digibank.app.data.db.AuditLogger;
import com.digibank.app.data.db.QueueDao;
import com.digibank.app.data.net.CityRepository;

/** Resident / municipal-staff workflow: RBAC + (optional) geofence + signing. */
public class StandardWorkflow extends VerificationWorkflow {
    public StandardWorkflow(CityRepository r, AuditLogger a, QueueDao q, LocationSource l) { super(r, a, q, l); }

    @Override protected void authenticateUser(CityCommand cmd) { gateway.require(cmd.permission()); }
    @Override protected boolean isEmergency() { return false; }
}
