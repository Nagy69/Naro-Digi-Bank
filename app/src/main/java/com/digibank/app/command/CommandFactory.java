package com.digibank.app.command;

/** Rebuilds a command from stored intent (used when draining the offline queue). */
public final class CommandFactory {
    private CommandFactory() {}
    public static CityCommand create(String type, String target, String payload) {
        switch (type) {
            case "PAY": return new PayCommand(target, payload.startsWith("TRY:") ? payload.substring(4) : "0");
            case "UNLOCK_CHARGER": return new UnlockChargerCommand(target);
            case "TOGGLE_STREETLIGHT": return new ToggleStreetlightCommand(target);
            case "EMERGENCY_OVERRIDE": return new EmergencyOverrideCommand(target);
            default: throw new IllegalArgumentException("unknown command " + type);
        }
    }
}
