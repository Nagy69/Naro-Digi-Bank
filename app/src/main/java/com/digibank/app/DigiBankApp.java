package com.digibank.app;

import android.app.Application;

import com.digibank.app.util.ThemeMode;

/** Application entry point: restores the saved appearance before any screen is shown. */
public class DigiBankApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        ThemeMode.install(this);
    }
}
