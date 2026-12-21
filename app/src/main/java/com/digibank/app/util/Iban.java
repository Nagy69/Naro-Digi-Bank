package com.digibank.app.util;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Turkish IBAN helpers (TRkk bbbbb r cccccccccccccccc = 26 characters, ISO 13616 mod-97 check).
 * The IBAN of every Naro user is DEMO data derived from the username under a fictitious bank code; it is not a real account.
 */
public final class Iban {
    /** Fictitious bank code used for the demo accounts. */
    public static final String DEMO_BANK = "00999";
    private Iban() {}

    public static String normalize(String s) { return s == null ? "" : s.replaceAll("\\s+", "").toUpperCase(Locale.ROOT); }

    public static boolean valid(String raw) {
        String s = normalize(raw);
        return s.matches("^TR[0-9]{24}$") && mod97(s) == 1;
    }

    /** Remainder of the rearranged IBAN (digits stay, letters become 10..35). A valid IBAN gives 1. */
    private static int mod97(String s) {
        String r = s.substring(4) + s.substring(0, 4);
        int rem = 0;
        for (int i = 0; i < r.length(); i++) {
            char c = r.charAt(i);
            int v = Character.isDigit(c) ? c - '0' : c - 'A' + 10;
            rem = (v > 9 ? rem * 100 + v : rem * 10 + v) % 97;
        }
        return rem;
    }

    /** Deterministic demo IBAN for a username (valid check digits). */
    public static String forUser(String username) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(("naro-iban|" + username).getBytes(StandardCharsets.UTF_8));
            BigInteger n = new BigInteger(1, h).mod(BigInteger.TEN.pow(16));
            String account = String.format(Locale.ROOT, "%016d", n);
            String bban = DEMO_BANK + "0" + account;               // 5 bank + 1 reserve + 16 account = 22
            int check = 98 - mod97("TR00" + bban);
            return "TR" + String.format(Locale.ROOT, "%02d", check) + bban;
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    /** TR12 3456 7890 ... in groups of four. */
    public static String format(String iban) {
        String s = normalize(iban);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i += 4) {
            if (i > 0) sb.append(' ');
            sb.append(s, i, Math.min(s.length(), i + 4));
        }
        return sb.toString();
    }

    /** First 4 and last 4 characters only (for logs and notes). */
    public static String mask(String iban) {
        String s = normalize(iban);
        return s.length() < 10 ? "****" : s.substring(0, 4) + "..." + s.substring(s.length() - 4);
    }
}
