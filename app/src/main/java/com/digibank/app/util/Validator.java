package com.digibank.app.util;

import java.util.regex.Pattern;

/** Input sanitisation (allow-list). Rejects anything that is not strictly expected. */
public final class Validator {
    private static final Pattern USER = Pattern.compile("^[A-Za-z0-9_.-]{3,24}$");
    private static final Pattern TARGET = Pattern.compile("^[a-z0-9-]{1,32}$");
    private static final Pattern PAYLOAD = Pattern.compile("^[A-Za-z0-9:._-]{0,64}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]{1,190}\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ()-]{7,20}$");
    private static final Pattern NAME = Pattern.compile("^[\\p{L} .'-]{2,60}$");
    private Validator() {}
    public static boolean email(String s) { return s != null && EMAIL.matcher(s).matches(); }
    public static boolean phone(String s) { return s != null && PHONE.matcher(s).matches(); }
    public static boolean fullName(String s) { return s != null && NAME.matcher(s).matches(); }
    /** 8+ characters with at least one digit (as promised by the register screen). */
    public static boolean password(String s) { return s != null && s.length() >= 8 && s.length() <= 128 && s.matches(".*[0-9].*"); }
    public static boolean user(String s) { return s != null && USER.matcher(s).matches(); }
    public static boolean target(String s) { return s != null && TARGET.matcher(s).matches(); }
    public static boolean payload(String s) { return s != null && PAYLOAD.matcher(s).matches(); }
}
