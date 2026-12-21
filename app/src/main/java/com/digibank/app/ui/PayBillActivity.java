package com.digibank.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.digibank.app.R;
import com.digibank.app.security.SecurityGateway;
import com.google.android.material.button.MaterialButton;

import java.util.Locale;

/** Pay a utility bill (demo). Confirmation dialog, then fingerprint/PIN, then the payment. */
public class PayBillActivity extends AppCompatActivity {
    private BillViewModel vm;
    private TextView tvResult;
    private int type = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!SecurityGateway.get().hasSession()) { finish(); return; }
        setContentView(R.layout.activity_paybill);
        vm = new ViewModelProvider(this).get(BillViewModel.class);
        if (b != null) type = b.getInt("type", 0);
        tvResult = findViewById(R.id.tvResult);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        TextView tvBalance = findViewById(R.id.tvBalance);
        vm.balance.observe(this, cents -> tvBalance.setText(String.format(Locale.US, "₺%,.2f", (cents == null ? 0 : cents) / 100.0)));

        MaterialButton btnType = findViewById(R.id.btnType);
        btnType.setText(BillViewModel.TYPES[type]);
        btnType.setOnClickListener(v -> {
            String[] names = new String[BillViewModel.TYPES.length];
            for (int i = 0; i < names.length; i++) names[i] = getString(BillViewModel.TYPES[i]);
            new AlertDialog.Builder(this).setTitle(R.string.bill_type)
                    .setSingleChoiceItems(names, type, (d, which) -> { type = which; btnType.setText(BillViewModel.TYPES[which]); d.dismiss(); })
                    .show();
        });

        TextView etSub = findViewById(R.id.etSubscriber), etAmount = findViewById(R.id.etAmount);
        findViewById(R.id.btnPay).setOnClickListener(v -> {
            String sub = etSub.getText().toString(), amount = etAmount.getText().toString();
            Msg bad = vm.validate(type, sub, amount);
            if (bad != null) { show(bad); return; }
            String body = getString(R.string.bill_confirm_body, String.format(Locale.US, "%,.2f", TransferViewModel.parseCents(amount) / 100.0),
                    getString(BillViewModel.TYPES[type]), sub.trim());
            final int t = type;
            new AlertDialog.Builder(this).setTitle(R.string.bill_confirm_title).setMessage(body)
                    .setPositiveButton(R.string.bill_pay, (d, w) ->
                            StepUpAuth.require(this, R.string.bill_title, () -> vm.pay(t, sub, amount)))
                    .setNegativeButton(android.R.string.cancel, null).show();
        });
        vm.result.observe(this, m -> {
            if (m == null) return;
            show(m);
            if (m.ok) { etSub.setText(""); etAmount.setText(""); }
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putInt("type", type); }

    private void show(Msg m) {
        tvResult.setText(m.text(this));
        tvResult.setBackgroundResource(m.ok ? R.drawable.bg_banner_ok : R.drawable.bg_card_sand);
        tvResult.setVisibility(android.view.View.VISIBLE);
    }
}
