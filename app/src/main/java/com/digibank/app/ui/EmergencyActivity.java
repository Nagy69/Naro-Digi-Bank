package com.digibank.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.digibank.app.R;
import com.digibank.app.security.SecurityGateway;

import static androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK;
import static androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL;

/** Emergency Override screen: BiometricPrompt (fingerprint or device PIN) gates the priority command. */
public class EmergencyActivity extends AppCompatActivity {
    private MainViewModel vm;
    private TextView out;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_emergency);
        vm = new ViewModelProvider(this).get(MainViewModel.class);
        out = findViewById(R.id.tvEmResult);
        findViewById(R.id.btnAuth).setOnClickListener(v -> authenticate());
        findViewById(R.id.btnOverride).setOnClickListener(v -> vm.emergency());
        vm.message.observe(this, m -> out.setText(m));
    }

    private void authenticate() {
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Emergency override")
                .setSubtitle("Verify your identity")
                .setAllowedAuthenticators(BIOMETRIC_WEAK | DEVICE_CREDENTIAL)
                .build();
        BiometricPrompt p = new BiometricPrompt(this, ContextCompat.getMainExecutor(this), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) {
                SecurityGateway.get().markBiometricVerified();   // valid for 30 s
                out.setText("Identity verified - send the override within 30 s.");
            }
            @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) { out.setText("Auth error: " + msg); }
        });
        p.authenticate(info);
    }
}
