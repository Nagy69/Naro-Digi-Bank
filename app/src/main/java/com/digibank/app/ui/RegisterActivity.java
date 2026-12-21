package com.digibank.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.digibank.app.R;
import com.digibank.app.security.Role;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

public class RegisterActivity extends AppCompatActivity {
    private AuthViewModel vm;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_register);
        vm = new ViewModelProvider(this).get(AuthViewModel.class);
        TextInputEditText name = findViewById(R.id.etName), email = findViewById(R.id.etEmail),
                phone = findViewById(R.id.etPhone), pass = findViewById(R.id.etPassword);
        ChipGroup roles = findViewById(R.id.cgRole);
        TextView err = findViewById(R.id.tvError);
        MaterialButton submit = findViewById(R.id.btnSubmit);
        android.widget.CheckBox terms = findViewById(R.id.cbTerms);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.tvSignIn).setOnClickListener(v -> { startActivity(new Intent(this, SignInActivity.class)); finish(); });

        submit.setOnClickListener(v -> {
            err.setVisibility(android.view.View.GONE);
            if (!terms.isChecked()) { err.setText("Please accept the terms to continue."); err.setVisibility(android.view.View.VISIBLE); return; }
            int id = roles.getCheckedChipId();
            Role role = id == R.id.chipStaff ? Role.MUNICIPAL_STAFF : id == R.id.chipResponder ? Role.EMERGENCY_RESPONDER : Role.RESIDENT;
            vm.register(String.valueOf(name.getText()), String.valueOf(email.getText()), String.valueOf(phone.getText()),
                    String.valueOf(pass.getText()), role);
        });
        vm.busy.observe(this, busy -> { submit.setEnabled(!busy); submit.setText(busy ? "Creating your account…" : "Create my account"); });
        vm.result.observe(this, r -> {
            if (r == null) return;
            if (r.ok) {
                Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
            } else { err.setText(r.message); err.setVisibility(android.view.View.VISIBLE); }
        });
    }
}
