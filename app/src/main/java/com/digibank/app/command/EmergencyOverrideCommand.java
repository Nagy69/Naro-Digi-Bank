package com.digibank.app.command;

import com.digibank.app.security.Permission;

/** Opens a gate for an emergency vehicle (biometric + GPS verified). */
public class EmergencyOverrideCommand implements CityCommand {
    private final String target;
    public EmergencyOverrideCommand(String target) { this.target = target; }
    @Override public String type() { return "EMERGENCY_OVERRIDE"; }
    @Override public String target() { return target; }
    @Override public String payload() { return ""; }
    @Override public Permission permission() { return Permission.EMERGENCY_OVERRIDE; }
    @Override public boolean needsProximity() { return true; }
}
