package com.digibank.app.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.digibank.app.R;
import com.digibank.app.data.db.LedgerEntity;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.workflow.AppContainer;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Full payment history (read-only view of the user's own ledger rows) and current balance. */
public class PaymentsActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SecurityGateway gw = SecurityGateway.get();
        if (!gw.hasSession()) { finish(); return; }
        setContentView(R.layout.activity_payments);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        String me = gw.userId();
        AppContainer c = AppContainer.get(this);
        TextView tvBalance = findViewById(R.id.tvBalance);
        LinearLayout list = findViewById(R.id.llPayments);
        c.db.ledgerDao().balance(me).observe(this, cents -> tvBalance.setText(money(cents == null ? 0 : cents)));
        c.db.ledgerDao().all(me).observe(this, rows -> render(list, rows));
    }

    private static String money(long cents) { return String.format(Locale.US, "%s₺%,.2f", cents < 0 ? "-" : "", Math.abs(cents) / 100.0); }

    private void render(LinearLayout list, List<LedgerEntity> rows) {
        list.removeAllViews();
        if (rows == null || rows.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(R.string.payments_empty);
            t.setTextColor(getColor(R.color.on_surface_variant)); t.setTextSize(14);
            list.addView(t); return;
        }
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        for (LedgerEntity e : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL); row.setPadding(0, 8, 0, 8);
            LinearLayout top = new LinearLayout(this); top.setOrientation(LinearLayout.HORIZONTAL);
            TextView name = new TextView(this);
            name.setText(LedgerLabels.label(e.kind));
            name.setTextColor(getColor(R.color.on_surface)); name.setTextSize(15); name.setTypeface(null, Typeface.BOLD);
            TextView amt = new TextView(this); amt.setText((e.amountCents >= 0 ? "+" : "") + money(e.amountCents));
            amt.setTextColor(getColor(e.amountCents >= 0 ? R.color.success : R.color.on_surface)); amt.setTextSize(15);
            top.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(amt);
            TextView sub = new TextView(this); sub.setText(f.format(new Date(e.createdAt)) + " · " + (e.note == null ? "" : e.note));
            sub.setTextColor(getColor(R.color.on_surface_variant)); sub.setTextSize(12);
            row.addView(top); row.addView(sub); list.addView(row);
        }
    }
}
