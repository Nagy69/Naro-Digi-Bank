package com.digibank.app.command;

import com.digibank.app.security.Permission;

/** Records a settled payment (already normalised to TRY by the wallet adapter) with the CityController. */
public class PayCommand implements CityCommand {
    private final String target, payload;
    public PayCommand(String target, String amountTry) { this.target = target; this.payload = "TRY:" + amountTry; }
    @Override public String type() { return "PAY"; }
    @Override public String target() { return target; }
    @Override public String payload() { return payload; }
    @Override public Permission permission() { return Permission.PAY; }
    @Override public boolean needsProximity() { return false; }
}
