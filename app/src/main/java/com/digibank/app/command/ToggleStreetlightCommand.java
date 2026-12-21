package com.digibank.app.command;

import com.digibank.app.security.Permission;

/** Toggles a streetlight (municipal staff only). */
public class ToggleStreetlightCommand implements CityCommand {
    private final String target;
    public ToggleStreetlightCommand(String target) { this.target = target; }
    @Override public String type() { return "TOGGLE_STREETLIGHT"; }
    @Override public String target() { return target; }
    @Override public String payload() { return ""; }
    @Override public Permission permission() { return Permission.TOGGLE_STREETLIGHT; }
    @Override public boolean needsProximity() { return false; }
}
