package com.digibank.app.security;

import java.util.EnumSet;
import java.util.Set;

/** RBAC roles. Least privilege: only EMERGENCY_RESPONDER can ever request an override. */
public enum Role {
    RESIDENT(EnumSet.of(Permission.PAY, Permission.UNLOCK_CHARGER, Permission.VIEW_TELEMETRY)),
    MUNICIPAL_STAFF(EnumSet.of(Permission.PAY, Permission.UNLOCK_CHARGER, Permission.TOGGLE_STREETLIGHT, Permission.VIEW_TELEMETRY)),
    EMERGENCY_RESPONDER(EnumSet.of(Permission.EMERGENCY_OVERRIDE, Permission.VIEW_TELEMETRY));

    private final Set<Permission> perms;
    Role(Set<Permission> p) { this.perms = p; }
    public boolean allows(Permission p) { return perms.contains(p); }
}
