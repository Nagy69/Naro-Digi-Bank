package com.digibank.app.data.db;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;

/** Writes hash-chained audit rows (non-repudiation + tamper evidence). */
public class AuditLogger {
    private final AuditDao dao;
    public AuditLogger(AuditDao dao) { this.dao = dao; }

    /** synchronized so concurrent commands keep a single, linear hash chain. */
    public synchronized void append(String userId, String type, String target, String nonce, String outcome, long latencyMs) {
        AuditEntity prev = dao.last();
        AuditEntity e = new AuditEntity();
        e.ts = System.currentTimeMillis(); e.userId = userId; e.type = type; e.target = target;
        e.nonce = nonce; e.outcome = outcome; e.latencyMs = latencyMs;
        e.prevHash = prev == null ? "GENESIS" : prev.hash;
        e.hash = hashOf(e);
        dao.insert(e);
    }

    private static String hashOf(AuditEntity e) {
        String s = e.prevHash + "|" + e.ts + "|" + e.userId + "|" + e.type + "|" + e.target + "|" + e.nonce + "|" + e.outcome + "|" + e.latencyMs;
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(Locale.ROOT, "%02x", b));
            return sb.toString();
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    /** @return -1 if the whole chain verifies, otherwise the id of the first broken row. */
    public long verifyChain() {
        List<AuditEntity> all = dao.all();
        String prev = "GENESIS";
        for (AuditEntity e : all) {
            if (!e.prevHash.equals(prev) || !e.hash.equals(hashOf(e))) return e.id;
            prev = e.hash;
        }
        return -1;
    }
}
