package com.digibank.app.data.net;

/** Plain JSON models for Retrofit/Gson. */
public final class Models {
    private Models() {}
    public static class EnrollRequest { public String deviceId; public EnrollRequest(String d) { deviceId = d; } }
    public static class EnrollResponse { public String secret; }               // base64, demo provisioning
    public static class CommandResponse { public String status; public String detail; public long serverMs; }
    public static class TelemetryResponse { public String grid; public int gridLoad; public boolean meterThrottled; public boolean override; }
}
