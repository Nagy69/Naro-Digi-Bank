package com.digibank.app.ui;

import static androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK;
import static androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL;

import android.content.pm.ApplicationInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.digibank.app.R;

/**
 * Step-up authentication for sensitive actions (sending money, revealing card details): fingerprint/face or the device PIN.
 * If the phone has no screen lock at all, the action is refused, except in debuggable builds (emulator testing).
 */
final class StepUpAuth {
    private StepUpAuth() {}

    static void require(FragmentActivity a, int titleRes, Runnable onOk) {
        int can = BiometricManager.from(a).canAuthenticate(BIOMETRIC_WEAK | DEVICE_CREDENTIAL);
        if (can == BiometricManager.BIOMETRIC_SUCCESS) {
            BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                    .setTitle(a.getString(titleRes))
                    .setSubtitle(a.getString(R.string.stepup_title))
                    .setAllowedAuthenticators(BIOMETRIC_WEAK | DEVICE_CREDENTIAL)
                    .build();
            new BiometricPrompt(a, ContextCompat.getMainExecutor(a), new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) { onOk.run(); }
                @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                    Toast.makeText(a, R.string.stepup_failed, Toast.LENGTH_SHORT).show();
                }
            }).authenticate(info);
        } else if ((a.getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            onOk.run();   // debug build on an emulator without a screen lock
        } else {
            Toast.makeText(a, R.string.stepup_unavailable, Toast.LENGTH_LONG).show();
        }
    }
}
