package com.digibank.app.security;

import android.security.keystore.KeyProperties;
import android.security.keystore.KeyProtection;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * HMAC-SHA256 signing with a key held in the Android Keystore.
 * The per-device secret is provisioned once by the CityController (/enroll) and imported with
 * PURPOSE_SIGN only: after import the raw key bytes can no longer be read back by the app or by malware.
 */
public final class KeystoreHmac {
    private static final String ALIAS = "digibank_hmac_v1";
    private static final String PROVIDER = "AndroidKeyStore";
    private static volatile SecretKey cached;

    private KeystoreHmac() {}

    private static KeyStore ks() throws GeneralSecurityException, IOException {
        KeyStore ks = KeyStore.getInstance(PROVIDER);
        ks.load(null);
        return ks;
    }

    public static boolean hasKey() {
        try { return ks().containsAlias(ALIAS); } catch (Exception e) { return false; }
    }

    public static void importKey(byte[] secret) throws GeneralSecurityException, IOException {
        KeyStore.SecretKeyEntry entry = new KeyStore.SecretKeyEntry(new SecretKeySpec(secret, "HmacSHA256"));
        KeyProtection prot = new KeyProtection.Builder(KeyProperties.PURPOSE_SIGN).build();
        ks().setEntry(ALIAS, entry, prot);
        cached = null;
    }

    /** @return lowercase hex HMAC-SHA256 of the message. */
    public static String sign(String message) throws GeneralSecurityException, IOException {
        SecretKey key = cached;
        if (key == null) { key = (SecretKey) ks().getKey(ALIAS, null); cached = key; }
        if (key == null) throw new GeneralSecurityException("Device not enrolled (no HMAC key)");
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(key);
        byte[] out = mac.doFinal(message.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(out.length * 2);
        for (byte b : out) sb.append(String.format(Locale.ROOT, "%02x", b));
        return sb.toString();
    }
}
