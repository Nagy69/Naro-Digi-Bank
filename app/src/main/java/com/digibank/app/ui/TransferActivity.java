package com.digibank.app.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.digibank.app.R;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.Iban;

import java.util.Locale;

/** Send money to an IBAN (demo). Confirmation dialog, then fingerprint/PIN, then the transfer. */
public class TransferActivity extends AppCompatActivity {
    private TransferViewModel vm;
    private TextView tvResult;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!SecurityGateway.get().hasSession()) { finish(); return; }
        setContentView(R.layout.activity_transfer);
        vm = new ViewModelProvider(this).get(TransferViewModel.class);
        tvResult = findViewById(R.id.tvResult);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        TextView tvBalance = findViewById(R.id.tvBalance);
        vm.balance.observe(this, cents -> tvBalance.setText(String.format(Locale.US, "₺%,.2f", (cents == null ? 0 : cents) / 100.0)));
        String mine = vm.myIban();
        ((TextView) findViewById(R.id.tvMyIban)).setText(mine);
        findViewById(R.id.btnCopyIban).setOnClickListener(v -> {
            ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("IBAN", Iban.normalize(mine)));
            Toast.makeText(this, R.string.iban_copied, Toast.LENGTH_SHORT).show();
        });

        TextView etName = findViewById(R.id.etName), etIban = findViewById(R.id.etIban),
                etAmount = findViewById(R.id.etAmount), etNote = findViewById(R.id.etNote);
        findViewById(R.id.btnSend).setOnClickListener(v -> {
            String name = etName.getText().toString(), iban = etIban.getText().toString(),
                    amount = etAmount.getText().toString(), note = etNote.getText().toString();
            Msg bad = vm.validate(name, iban, amount, note);
            if (bad != null) { show(bad); return; }
            String body = getString(R.string.transfer_confirm_body, String.format(Locale.US, "%,.2f", TransferViewModel.parseCents(amount) / 100.0),
                    name.trim(), Iban.format(iban));
            new AlertDialog.Builder(this).setTitle(R.string.transfer_confirm_title).setMessage(body)
                    .setPositiveButton(R.string.transfer_send, (d, w) ->
                            StepUpAuth.require(this, R.string.transfer_title, () -> vm.send(name, iban, amount, note)))
                    .setNegativeButton(android.R.string.cancel, null).show();
        });
        vm.result.observe(this, m -> {
            if (m == null) return;
            show(m);
            if (m.ok) { etName.setText(""); etIban.setText(""); etAmount.setText(""); etNote.setText(""); }
        });
    }

    private void show(Msg m) {
        tvResult.setText(m.text(this));
        tvResult.setBackgroundResource(m.ok ? R.drawable.bg_banner_ok : R.drawable.bg_card_sand);
        tvResult.setVisibility(android.view.View.VISIBLE);
    }
}
