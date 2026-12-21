package com.digibank.app.command;

/** Wire format sent to the CityController. The signature covers every other field (see canonical()). */
public class SignedCommand {
    public String type, target, payload, userId, role, deviceId, nonce, signature;
    public long timestamp;

    /** Canonical string that is HMAC-signed. Server rebuilds it identically. */
    public String canonical() {
        return type + "|" + target + "|" + payload + "|" + userId + "|" + role + "|" + deviceId + "|" + nonce + "|" + timestamp;
    }
}
