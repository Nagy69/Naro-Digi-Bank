package com.digibank.app;

/** Central, compile-time configuration. Edit these before running. */
public final class Config {
    private Config() {}

    /** 10.0.2.2 = the host PC as seen from the Android emulator (where MockCityController runs). */
    public static final String BASE_URL = "http://10.0.2.2:8080/";

    /** Certificate pinning is applied automatically when BASE_URL is https:// (replace with your real pin). */
    public static final String PIN_HOST = "citycontroller.example.com";
    public static final String PIN_SHA256 = "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    /** Simulated EV charger / gate location. Set the emulator location (Extended controls > Location) near this. */
    public static final double CHARGER_LAT = 39.9700;
    public static final double CHARGER_LON = 32.7400;
    /** Geofence radius in metres (trade-off: small = safer but more false rejections due to GPS drift). */
    public static final float GEOFENCE_RADIUS_M = 150f;

    public static final long LATENCY_BUDGET_MS = 250;
    public static final long BIOMETRIC_VALID_MS = 30_000;

    /** Bonus: e-mail settings. The Gmail *app password* is read from local.properties (mail.appPassword) at build time. */
    public static final String MAIL_USER = "adham202233@gmail.com";
    public static final String MAIL_APP_PASSWORD = com.digibank.app.BuildConfig.MAIL_APP_PASSWORD;
    public static final String MAIL_TO = "adham202233@gmail.com";
}
