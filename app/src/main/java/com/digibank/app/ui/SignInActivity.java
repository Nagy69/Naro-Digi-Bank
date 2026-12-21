package com.digibank.app.ui;

import static androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK;
import static androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.digibank.app.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class SignInActivity extends AppCompatActivity {
    private AuthViewModel vm;
    private TextView err;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_sign_in);
        vm = new ViewModelProvider(this).get(AuthViewModel.class);
        TextInputEditText email = findViewById(R.id.etEmail), pass = findViewById(R.id.etPassword);
        err = findViewById(R.id.tvError);
        MaterialButton submit = findViewById(R.id.btnSubmit);
        if (vm.lastEmail() != null) email.setText(vm.lastEmail());

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.tvCreate).setOnClickListener(v -> { startActivity(new Intent(this, RegisterActivity.class)); finish(); });
        findViewById(R.id.tvForgot).setOnClickListener(v -> forgot(String.valueOf(email.getText())));
        vm.resetResult.observe(this, r -> { if (r == null) return; Toast.makeText(this, r.message, Toast.LENGTH_LONG).show(); });
        submit.setOnClickListener(v -> { err.setVisibility(android.view.View.GONE);
            vm.login(String.valueOf(email.getText()), String.valueOf(pass.getText())); });
        findViewById(R.id.btnBiometric).setOnClickListener(v -> biometric());
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            findViewById(R.id.llDemo).setVisibility(android.view.View.VISIBLE);
            findViewById(R.id.btnDemoResident).setOnClickListener(v -> vm.demoLogin(com.digibank.app.security.Role.RESIDENT));
            findViewById(R.id.btnDemoStaff).setOnClickListener(v -> vm.demoLogin(com.digibank.app.security.Role.MUNICIPAL_STAFF));
            findViewById(R.id.btnDemoResponder).setOnClickListener(v -> vm.demoLogin(com.digibank.app.security.Role.EMERGENCY_RESPONDER));
        }

        vm.busy.observe(this, busy -> { submit.setEnabled(!busy); submit.setText(busy ? "Signing you in securely…" : "Sign in to Naro"); });
        vm.result.observe(this, r -> {
            if (r == null) return;
            if (r.ok) startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            else show(r.message);
        });
    }

    /** Reset: confirm the device owner (PIN / fingerprint), then ask for a new password. */
    private void forgot(String email) {
        if (email.trim().isEmpty()) { show("Enter your email first, then tap Forgot password."); return; }
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Reset your password").setSubtitle("Confirm it's you with your device PIN or fingerprint")
                .setAllowedAuthenticators(BIOMETRIC_WEAK | DEVICE_CREDENTIAL).build();
        new BiometricPrompt(this, ContextCompat.getMainExecutor(this), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) { askNewPassword(email); }
            @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) { show("Reset cancelled: " + msg); }
        }).authenticate(info);
    }

    private void askNewPassword(String email) {
        android.widget.EditText et = new android.widget.EditText(this);
        et.setHint("New password (8+ characters, one number)");
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setPadding(48, 16, 48, 0); box.addView(et);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Choose a new password").setView(box)
                .setPositiveButton("Save", (d, w) -> vm.resetPassword(email, et.getText().toString()))
                .setNegativeButton("Cancel", null).show();
    }

    private void show(String m) { err.setText(m); err.setVisibility(android.view.View.VISIBLE); }

    private void biometric() {
        if (vm.lastEmail() == null) { show("Sign in with your password once before using biometrics."); return; }
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Sign in to Naro").setSubtitle("Confirm it's you")
                .setAllowedAuthenticators(BIOMETRIC_WEAK | DEVICE_CREDENTIAL).build();
        new BiometricPrompt(this, ContextCompat.getMainExecutor(this), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) { vm.loginAfterBiometric(); }
            @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) { show("Biometric check: " + msg); }
        }).authenticate(info);
    }
}
