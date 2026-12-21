import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/**
 * Mock CityController (OT side). Plain JDK, no dependencies:   javac MockCityController.java && java MockCityController [port]
 * Enforces, independently of the app (zero trust): HMAC-SHA256 signature, 30 s timestamp window,
 * single-use nonces (replay protection), server-side RBAC, payment-before-unlock, priority lane for X-Priority: HIGH.
 */
public class MockCityController {
    static final long WINDOW_MS = 30_000;
    static final Map<String, byte[]> deviceKeys = new ConcurrentHashMap<>();
    static final Map<String, Long> seenNonces = new ConcurrentHashMap<>();       // nonce -> expiry
    static final Map<String, Integer> paidKopeks = new ConcurrentHashMap<>();   // user -> paid amount in 1/100 TRY
    static final int TARIFF = 5000;                                              // 50.00 TRY
    static volatile boolean override = false, meterThrottled = false;
    static final Semaphore normalLane = new Semaphore(4);                        // scarce capacity for NORMAL traffic
    static final Random rnd = new Random();
    static final Map<String, Set<String>> RBAC = new HashMap<>();

    static {
        RBAC.put("RESIDENT", Set.of("PAY", "UNLOCK_CHARGER"));
        RBAC.put("MUNICIPAL_STAFF", Set.of("PAY", "UNLOCK_CHARGER", "TOGGLE_STREETLIGHT"));
        RBAC.put("EMERGENCY_RESPONDER", Set.of("EMERGENCY_OVERRIDE"));
    }

    public static void main(String[] a) throws Exception {
        int port = a.length > 0 ? Integer.parseInt(a[0]) : 8080;
        HttpServer s = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 256);
        s.setExecutor(Executors.newFixedThreadPool(64));
        s.createContext("/enroll", MockCityController::enroll);
        s.createContext("/command", MockCityController::command);
        s.createContext("/telemetry", MockCityController::telemetry);
        s.createContext("/admin/throttle", ex -> { meterThrottled = !meterThrottled; reply(ex, 200, "{\"meterThrottled\":" + meterThrottled + "}"); });
        s.start();
        System.out.println("MockCityController listening on :" + port);
    }

    // ---------------------------------------------------------------------------------------------
    static void enroll(HttpExchange ex) throws IOException {
        String body = read(ex);
        String dev = field(body, "deviceId");
        if (dev == null || !dev.matches("[A-Za-z0-9-]{3,40}")) { reply(ex, 400, "{\"status\":\"BAD_REQUEST\"}"); return; }
        byte[] key = deviceKeys.computeIfAbsent(dev, d -> { byte[] k = new byte[32]; new SecureRandom().nextBytes(k); return k; });
        reply(ex, 200, "{\"secret\":\"" + Base64.getEncoder().encodeToString(key) + "\"}");
        System.out.println("[enroll] " + dev);
    }

    static void command(HttpExchange ex) throws IOException {
        long t0 = System.nanoTime();
        boolean high = "HIGH".equals(ex.getRequestHeaders().getFirst("X-Priority"));
        boolean gotPermit = false;
        try {
            if (!high) {                       // congested public lane: NORMAL traffic queues for a permit, HIGH never does
                try { gotPermit = normalLane.tryAcquire(2, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
                if (!gotPermit) { reply(ex, 503, "{\"status\":\"BUSY\"}"); return; }
            }
            String body = read(ex);
            String type = field(body, "type"), target = field(body, "target"), payload = field(body, "payload"),
                    user = field(body, "userId"), role = field(body, "role"), dev = field(body, "deviceId"),
                    nonce = field(body, "nonce"), sig = field(body, "signature"), ts = field(body, "timestamp");
            if (type == null || target == null || payload == null || user == null || role == null || dev == null
                    || nonce == null || sig == null || ts == null) { respond(ex, 400, "BAD_REQUEST", user, type, t0); return; }
            byte[] key = deviceKeys.get(dev);
            if (key == null) { respond(ex, 401, "UNKNOWN_DEVICE", user, type, t0); return; }
            String canonical = type + "|" + target + "|" + payload + "|" + user + "|" + role + "|" + dev + "|" + nonce + "|" + ts;
            if (!MessageDigest.isEqual(hmac(key, canonical).getBytes(StandardCharsets.UTF_8), sig.getBytes(StandardCharsets.UTF_8))) {
                respond(ex, 401, "BAD_SIGNATURE", user, type, t0); return; }
            long tsv; try { tsv = Long.parseLong(ts); } catch (NumberFormatException e) { respond(ex, 400, "BAD_REQUEST", user, type, t0); return; }
            long now = System.currentTimeMillis();
            if (Math.abs(now - tsv) > WINDOW_MS) { respond(ex, 401, "STALE", user, type, t0); return; }
            purge(now);
            if (seenNonces.putIfAbsent(nonce, now + 2 * WINDOW_MS) != null) { respond(ex, 409, "REPLAY", user, type, t0); return; }
            if (!RBAC.getOrDefault(role, Set.of()).contains(type)) { respond(ex, 403, "FORBIDDEN", user, type, t0); return; }

            switch (type) {
                case "PAY": {
                    int amt = (int) Math.round(Double.parseDouble(payload.replaceFirst("^TRY:", "")) * 100);
                    paidKopeks.merge(user, amt, Integer::sum);
                    break; }
                case "UNLOCK_CHARGER": {
                    int paid = paidKopeks.getOrDefault(user, 0);
                    if (paid < TARIFF) { respond(ex, 402, "UNPAID", user, type, t0); return; }
                    paidKopeks.put(user, paid - TARIFF);
                    break; }
                case "EMERGENCY_OVERRIDE": override = true;
                    Executors.newSingleThreadScheduledExecutor().schedule(() -> override = false, 10, TimeUnit.SECONDS); break;
                case "TOGGLE_STREETLIGHT": break;
                default: respond(ex, 400, "BAD_REQUEST", user, type, t0); return;
            }
            if (!high) Thread.sleep(5 + rnd.nextInt(20));   // actuation work
            respond(ex, 200, "OK", user, type, t0);
        } catch (Exception e) {
            reply(ex, 500, "{\"status\":\"ERROR\"}");
        } finally { if (gotPermit) normalLane.release(); }
    }

    static void telemetry(HttpExchange ex) throws IOException {
        reply(ex, 200, "{\"grid\":\"" + (override ? "EMERGENCY" : "NORMAL") + "\",\"gridLoad\":" + (40 + rnd.nextInt(30))
                + ",\"meterThrottled\":" + meterThrottled + ",\"override\":" + override + "}");
    }

    // ---------------------------------------------------------------------------------------------
    static void respond(HttpExchange ex, int code, String status, String user, String type, long t0) throws IOException {
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("[cmd] %-20s %-18s user=%s %dms%n", status, type, user, ms);
        reply(ex, code, "{\"status\":\"" + status + "\",\"serverMs\":" + ms + "}");
    }
    static void purge(long now) { if (seenNonces.size() > 5000) seenNonces.values().removeIf(v -> v < now); }
    static String hmac(byte[] key, String msg) {
        try {
            Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256"));
            StringBuilder sb = new StringBuilder();
            for (byte b : m.doFinal(msg.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    static String read(HttpExchange ex) throws IOException { return new String(ex.getRequestBody().readNBytes(8192), StandardCharsets.UTF_8); }
    static String field(String json, String k) {
        Matcher m = Pattern.compile("\"" + k + "\"\\s*:\\s*(?:\"([^\"]*)\"|(-?\\d+))").matcher(json);
        return m.find() ? (m.group(1) != null ? m.group(1) : m.group(2)) : null;
    }
    static void reply(HttpExchange ex, int code, String json) throws IOException {
        byte[] b = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream o = ex.getResponseBody()) { o.write(b); }
    }
}
