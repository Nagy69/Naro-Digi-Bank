package com.digibank.app.data.net;

import java.io.IOException;
import java.util.Random;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Test-only network profile injected at the OkHttp layer (in addition to the emulator's own throttling).
 * CONGESTED models a saturated public API: normal traffic is slowed, X-Priority: HIGH traffic is not.
 */
public class NetworkSimulator implements Interceptor {
    public enum Profile { NONE, LTE, THREE_G, CONGESTED, OFFLINE }
    private static volatile Profile profile = Profile.NONE;
    private static final Random RNG = new Random();

    public static void set(Profile p) { profile = p; }
    public static Profile get() { return profile; }

    @Override public Response intercept(Chain chain) throws IOException {
        Request req = chain.request();
        boolean high = "HIGH".equals(req.header("X-Priority"));
        long delay = 0;
        switch (profile) {
            case LTE: delay = 40 + RNG.nextInt(40); break;
            case THREE_G: delay = 300 + RNG.nextInt(200); break;
            case CONGESTED: delay = high ? 20 : 600 + RNG.nextInt(600); break;
            case OFFLINE: throw new IOException("simulated offline");
            default: break;
        }
        if (delay > 0) { try { Thread.sleep(delay); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("interrupted"); } }
        return chain.proceed(req);
    }
}
