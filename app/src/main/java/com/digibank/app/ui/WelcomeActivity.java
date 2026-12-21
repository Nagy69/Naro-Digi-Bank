package com.digibank.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.digibank.app.R;

/** Launcher screen (Naro design): entry to register / sign in. */
public class WelcomeActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_welcome);
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            com.digibank.app.util.MainThreadWatchdog.start();
            android.view.View reset = findViewById(R.id.tvDebugReset);
            reset.setVisibility(android.view.View.VISIBLE);
            // Wipes the app's database, preferences and files (Keystore key included), then the process restarts clean.
            reset.setOnClickListener(v -> ((android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE)).clearApplicationUserData());
        }
        findViewById(R.id.btnOpenAccount).setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        findViewById(R.id.btnSignIn).setOnClickListener(v -> startActivity(new Intent(this, SignInActivity.class)));
    }
}
