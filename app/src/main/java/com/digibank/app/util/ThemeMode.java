package com.digibank.app.util;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatDelegate;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Appearance setting: system / light / dark.
 * The choice is not sensitive, so it is kept in plain SharedPreferences.
 */
public final class ThemeMode {
    public static final String SYSTEM = "system", LIGHT = "light", DARK = "dark";
    private static final String PREFS = "naro_appearance", KEY = "mode";
    private static String current = SYSTEM;
    private static final Map<Activity, String> applied = new WeakHashMap<>();

    private ThemeMode() {}

    public static String get() { return current; }


    /** Call once from Application.onCreate. */
    public static void install(Application app) {
        SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY, SYSTEM);
        current = valid(saved) ? saved : (saved != null && saved.startsWith("glass")) ? DARK : SYSTEM;   // the retired Glass look falls back to Dark
        applyNightMode();
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            // Runs inside super.onCreate(), i.e. before the activity inflates its layout.
            @Override public void onActivityCreated(Activity a, Bundle b) {
                applied.put(a, current);
            }
            // If the look was changed on another screen, rebuild this one when it comes back.
            @Override public void onActivityResumed(Activity a) {
                String was = applied.get(a);
                if (was != null && !was.equals(current)) a.recreate();
            }
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) { applied.remove(a); }
        });
    }

    public static void set(Context c, String mode) {
        if (!valid(mode)) return;
        current = mode;
        c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mode).apply();
        applyNightMode();
    }

    private static void applyNightMode() {
        int night = LIGHT.equals(current) ? AppCompatDelegate.MODE_NIGHT_NO
                : DARK.equals(current) ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        AppCompatDelegate.setDefaultNightMode(night);
    }

    private static boolean valid(String m) { return SYSTEM.equals(m) || LIGHT.equals(m) || DARK.equals(m); }
}
