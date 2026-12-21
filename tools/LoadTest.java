import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;

/**
 * Host-side latency / availability benchmark against MockCityController (real HMAC-SHA256 signing, real HTTP).
 * It measures the signing + network + server path from a JVM on the PC. It is NOT a measurement of the Android
 * device: the in-app Live Security Monitor produces the on-device numbers.
 *   java LoadTest http://localhost:8080 [requests] [threads]
 * Scenario A: NORMAL priority lane   Scenario B: HIGH priority lane   - both while 'background congestion' hammers NORMAL lane.
 */
public class LoadTest {
    static HttpClient http = HttpClient.newBuilder().executor(Executors.newFixedThreadPool(64)).build();
    static String base; static byte[] key; static final String DEV = "dev-loadtest";

    public static void main(String[] a) throws Exception {
        base = a.length > 0 ? a[0] : "http://localhost:8080";
        int n = a.length > 1 ? Integer.parseInt(a[1]) : 2000, threads = a.length > 2 ? Integer.parseInt(a[2]) : 16;
        key = Base64.getDecoder().decode(field(post("/enroll", "{\"deviceId\":\"" + DEV + "\"}", null), "secret"));

        System.out.println("== Idle network ==");
        run("NORMAL, no congestion", "NORMAL", "TOGGLE_STREETLIGHT", "MUNICIPAL_STAFF", n, threads);

        // background congestion: 48 threads flood the NORMAL lane for the duration of the next two scenarios
        AtomicBoolean stop = new AtomicBoolean(); ExecutorService bg = Executors.newFixedThreadPool(48);
        for (int i = 0; i < 48; i++) bg.execute(() -> { while (!stop.get()) { try { post("/command", cmd("TOGGLE_STREETLIGHT", "light-07", "MUNICIPAL_STAFF"), "NORMAL"); } catch (Exception ignored) { } } });
        Thread.sleep(1500);
        System.out.println("== Congested public lane (48 flooding threads) ==");
        run("NORMAL under congestion", "NORMAL", "TOGGLE_STREETLIGHT", "MUNICIPAL_STAFF", 400, 8);
        run("HIGH (emergency) under congestion", "HIGH", "EMERGENCY_OVERRIDE", "EMERGENCY_RESPONDER", n, threads);
        stop.set(true); bg.shutdownNow(); System.exit(0);
    }

    static void run(String label, String prio, String type, String role, int n, int threads) throws Exception {
        List<Long> lat = Collections.synchronizedList(new ArrayList<>()); AtomicInteger ok = new AtomicInteger();
        ExecutorService ex = Executors.newFixedThreadPool(threads); CountDownLatch done = new CountDownLatch(n);
        for (int i = 0; i < n; i++) ex.execute(() -> {
            long t0 = System.nanoTime();
            try { String r = post("/command", cmd(type, type.startsWith("EMERG") ? "gate-01" : "light-07", role), prio); if ("OK".equals(field(r, "status"))) ok.incrementAndGet(); }
            catch (Exception ignored) { }
            lat.add((System.nanoTime() - t0) / 1_000_000); done.countDown();
        });
        done.await(); ex.shutdown();
        Collections.sort(lat);
        System.out.printf("%-38s n=%d  p50=%d ms  p95=%d ms  p99=%d ms  max=%d ms  success=%.2f%%%n", label, n,
                lat.get(n / 2), lat.get((int) Math.ceil(.95 * n) - 1), lat.get((int) Math.ceil(.99 * n) - 1), lat.get(n - 1), 100.0 * ok.get() / n);
    }

    static String cmd(String type, String target, String role) throws Exception {
        String nonce = UUID.randomUUID().toString(); long ts = System.currentTimeMillis();
        String canon = type + "|" + target + "||bench|" + role + "|" + DEV + "|" + nonce + "|" + ts;
        Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256"));
        StringBuilder sig = new StringBuilder(); for (byte b : m.doFinal(canon.getBytes(StandardCharsets.UTF_8))) sig.append(String.format("%02x", b));
        return "{\"type\":\"" + type + "\",\"target\":\"" + target + "\",\"payload\":\"\",\"userId\":\"bench\",\"role\":\"" + role + "\",\"deviceId\":\"" + DEV
                + "\",\"nonce\":\"" + nonce + "\",\"signature\":\"" + sig + "\",\"timestamp\":" + ts + "}";
    }
    static String post(String path, String json, String prio) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).timeout(java.time.Duration.ofSeconds(5)).header("Content-Type", "application/json");
        if (prio != null) b.header("X-Priority", prio);
        return http.send(b.POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString()).body();
    }
    static String field(String j, String k) { Matcher m = Pattern.compile("\"" + k + "\"\\s*:\\s*\"([^\"]*)\"").matcher(j); return m.find() ? m.group(1) : null; }
}
