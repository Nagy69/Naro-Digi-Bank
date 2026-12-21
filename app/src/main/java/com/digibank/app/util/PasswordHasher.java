package com.digibank.app.util;

import android.util.Base64;

import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Salted PBKDF2-HMAC-SHA256 password hashing (CPU-hard, per-user random salt, constant-time compare). */
public final class PasswordHasher {
    private static final int ITERATIONS = 120_000, KEY_BITS = 256, SALT_BYTES = 16;
    private PasswordHasher() {}

    public static String newSalt() {
        byte[] s = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(s);
        return Base64.encodeToString(s, Base64.NO_WRAP);
    }

    public static String hash(char[] password, String saltB64) {
        PBEKeySpec spec = new PBEKeySpec(password, Base64.decode(saltB64, Base64.NO_WRAP), ITERATIONS, KEY_BITS);
        try {
            byte[] h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.encodeToString(h, Base64.NO_WRAP);
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }

    public static boolean verify(char[] password, String saltB64, String expectedB64) {
        if (saltB64 == null || expectedB64 == null) return false;
        String got = hash(password, saltB64);
        return MessageDigest.isEqual(got.getBytes(), expectedB64.getBytes());
    }
}
