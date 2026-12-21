package com.digibank.app.command;

import com.digibank.app.security.Permission;

/** COMMAND pattern (#2): each physical/financial action is an object; signing is applied by the workflow. */
public interface CityCommand {
    String type();
    String target();
    /** Extra signed data (e.g. "TRY:50.00" for payments). Must match ^[A-Za-z0-9:._-]{0,64}$ */
    String payload();
    Permission permission();
    /** True if the user must be physically near the target (GPS geofence). */
    boolean needsProximity();
}
