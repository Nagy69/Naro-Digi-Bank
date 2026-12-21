import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/**
 * Stand-in for the Burp/ZAP evidence: acts as a man-in-the-middle that captured a valid signed request,
 * then (1) replays it, (2) tampers with it, (3) delays it, (4) forges a privilege. Run against MockCityController.
 *   javac AttackSimulator.java && java AttackSimulator http://localhost:8080
 */
public class AttackSimulator {
    static HttpClient http = HttpClient.newHttpClient();
    static String base;

    public static void main(String[] a) throws Exception {
        base = a.length > 0 ? a[0] : "http://localhost:8080";
        String dev = "dev-attacktest";
        byte[] key = Base64.getDecoder().decode(field(post("/enroll", "{\"deviceId\":\"" + dev + "\"}")[1], "secret"));

        String legit = cmd(key, dev, "TOGGLE_STREETLIGHT", "light-07", "", "staff1", "MUNICIPAL_STAFF", UUID.randomUUID().toString(), System.currentTimeMillis());
        System.out.println("1. legitimate command             -> " + status(post("/command", legit)));
        System.out.println("2. REPLAY of captured request      -> " + status(post("/command", legit)));

        String tampered = legit.replace("light-07", "light-99");
        System.out.println("3. TAMPERED target (sig unchanged) -> " + status(post("/command", tampered)));

        String old = cmd(key, dev, "TOGGLE_STREETLIGHT", "light-07", "", "staff1", "MUNICIPAL_STAFF", UUID.randomUUID().toString(), System.currentTimeMillis() - 120_000);
        System.out.println("4. DELAYED (2 min old) command     -> " + status(post("/command", old)));

        String esc = cmd(key, dev, "EMERGENCY_OVERRIDE", "gate-01", "", "res1", "RESIDENT", UUID.randomUUID().toString(), System.currentTimeMillis());
        System.out.println("5. RESIDENT forges override        -> " + status(post("/command", esc)));

        String unpaid = cmd(key, dev, "UNLOCK_CHARGER", "charger-01", "", "res1", "RESIDENT", UUID.randomUUID().toString(), System.currentTimeMillis());
        System.out.println("6. UNLOCK without payment          -> " + status(post("/command", unpaid)));

        String wrongKey = cmd(new byte[32], dev, "TOGGLE_STREETLIGHT", "light-07", "", "staff1", "MUNICIPAL_STAFF", UUID.randomUUID().toString(), System.currentTimeMillis());
        System.out.println("7. FORGED signature (wrong key)    -> " + status(post("/command", wrongKey)));
    }

    static String cmd(byte[] key, String dev, String type, String target, String payload, String user, String role, String nonce, long ts) throws Exception {
        String canon = type + "|" + target + "|" + payload + "|" + user + "|" + role + "|" + dev + "|" + nonce + "|" + ts;
        Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256"));
        StringBuilder sig = new StringBuilder(); for (byte b : m.doFinal(canon.getBytes(StandardCharsets.UTF_8))) sig.append(String.format("%02x", b));
        return "{\"type\":\"" + type + "\",\"target\":\"" + target + "\",\"payload\":\"" + payload + "\",\"userId\":\"" + user + "\",\"role\":\"" + role
                + "\",\"deviceId\":\"" + dev + "\",\"nonce\":\"" + nonce + "\",\"signature\":\"" + sig + "\",\"timestamp\":" + ts + "}";
    }
    static String[] post(String path, String json) throws Exception {
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
        return new String[]{String.valueOf(r.statusCode()), r.body()};
    }
    static String status(String[] r) { return "HTTP " + r[0] + " " + field(r[1], "status"); }
    static String field(String j, String k) { Matcher m = Pattern.compile("\"" + k + "\"\\s*:\\s*\"([^\"]*)\"").matcher(j); return m.find() ? m.group(1) : null; }
}
