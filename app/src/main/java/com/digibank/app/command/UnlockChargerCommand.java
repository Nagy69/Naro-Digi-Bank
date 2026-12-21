package com.digibank.app.command;

import com.digibank.app.security.Permission;

/** Unlocks an EV charger after settled payment. */
public class UnlockChargerCommand implements CityCommand {
    private final String target;
    public UnlockChargerCommand(String target) { this.target = target; }
    @Override public String type() { return "UNLOCK_CHARGER"; }
    @Override public String target() { return target; }
    @Override public String payload() { return ""; }
    @Override public Permission permission() { return Permission.UNLOCK_CHARGER; }
    @Override public boolean needsProximity() { return true; }
}
