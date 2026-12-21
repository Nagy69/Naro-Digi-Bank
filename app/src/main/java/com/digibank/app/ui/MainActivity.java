package com.digibank.app.ui;

import android.Manifest;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.digibank.app.R;
import com.digibank.app.security.Permission;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.ProfilePhoto;
import com.digibank.app.util.Telemetry;

import com.digibank.app.data.db.LedgerEntity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.List;

/** Home dashboard (Naro design). View only: observes LiveData and forwards clicks to the ViewModel. */
public class MainActivity extends AppCompatActivity {
    private MainViewModel vm;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SecurityGateway gw = SecurityGateway.get();
        if (!gw.hasSession()) {   // no session (e.g. process restarted): back to the welcome screen
            startActivity(new Intent(this, WelcomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        vm = new ViewModelProvider(this).get(MainViewModel.class);
        vm.onSignedIn();

        List<String> perms = new ArrayList<>();
        perms.add(Manifest.permission.ACCESS_FINE_LOCATION);
        perms.add(Manifest.permission.ACCESS_COARSE_LOCATION); // Android 12+: user may grant approximate only
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(perms.toArray(new String[0]), 1);

        String full = AuthViewModel.displayName(this);
        String first = full.isEmpty() ? gw.userId() : full.split(" ")[0];
        ((TextView) findViewById(R.id.tvGreeting)).setText(getString(R.string.hello_name, first));
        ((TextView) findViewById(R.id.tvRole)).setText(gw.role().name().replace('_', ' ').toLowerCase() + " · " + gw.userId());

        // Dim the actions this role may not request (they stay tappable so the server-side denial can be demonstrated).
        dim(R.id.btnUnlock, gw.role().allows(Permission.UNLOCK_CHARGER));
        dim(R.id.btnToggle, gw.role().allows(Permission.TOGGLE_STREETLIGHT));
        dim(R.id.btnEmergency, gw.role().allows(Permission.EMERGENCY_OVERRIDE));
        dim(R.id.btnPay, gw.role().allows(Permission.PAY));

        EditText etAmount = findViewById(R.id.etAmount);
        Spinner spCur = findViewById(R.id.spCurrency);
        spCur.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, vm.wallet().currencies()));

        TextView tvLat = findViewById(R.id.tvLatency), tvStatus = findViewById(R.id.tvStatus),
                tvGrid = findViewById(R.id.tvGrid), tvAlerts = findViewById(R.id.tvAlerts), tvMsg = findViewById(R.id.tvMsg);

        // OBSERVER pattern: every telemetry value is pushed to the UI via LiveData.
        vm.message.observe(this, m -> { tvMsg.setText(m); tvMsg.setVisibility(m == null || m.isEmpty() ? View.GONE : View.VISIBLE); });
        vm.grid.observe(this, tvGrid::setText);
        Telemetry t = Telemetry.get();
        t.lastLatencyMs.observe(this, v -> tvLat.setText(v + " ms  (budget 250 ms)"));
        t.lastStatus.observe(this, s -> tvStatus.setText("Status: " + s));
        t.intrusionAlerts.observe(this, n -> tvAlerts.setText("Intrusion alerts: " + n + "  last: " + t.lastAlert.getValue()));

        TextView tvBalance = findViewById(R.id.tvBalance);
        vm.balance.observe(this, cents -> tvBalance.setText(money(cents == null ? 0 : cents)));
        LinearLayout list = findViewById(R.id.llActivity);
        vm.activity.observe(this, rows -> renderActivity(list, rows));
        findViewById(R.id.btnTopUp).setOnClickListener(v -> vm.topUp((String) spCur.getSelectedItem(), etAmount.getText().toString().trim()));
        findViewById(R.id.btnPay).setOnClickListener(v -> vm.pay((String) spCur.getSelectedItem(), etAmount.getText().toString().trim()));
        findViewById(R.id.btnUnlock).setOnClickListener(v -> vm.unlock());
        findViewById(R.id.btnToggle).setOnClickListener(v -> vm.toggleLight());
        findViewById(R.id.btnSendMoney).setOnClickListener(v -> startActivity(new Intent(this, TransferActivity.class)));
        findViewById(R.id.btnPayBill).setOnClickListener(v -> startActivity(new Intent(this, PayBillActivity.class)));
        findViewById(R.id.btnExport).setOnClickListener(v -> vm.exportUsers());
        findViewById(R.id.btnEmergency).setOnClickListener(v -> startActivity(new Intent(this, EmergencyActivity.class)));
        findViewById(R.id.btnMonitor).setOnClickListener(v -> startActivity(new Intent(this, MonitorActivity.class)));
        View.OnClickListener openMenu = v -> startActivity(new Intent(this, MenuActivity.class));
        findViewById(R.id.btnMenu).setOnClickListener(openMenu);
        findViewById(R.id.ivAvatar).setOnClickListener(openMenu);
        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            gw.endSession();
            startActivity(new Intent(this, WelcomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        });
        vm.startPolling();
    }

    @Override protected void onResume() {
        super.onResume();
        SecurityGateway g = SecurityGateway.get();
        android.widget.ImageView av = findViewById(R.id.ivAvatar);
        if (av != null && g.hasSession()) ProfilePhoto.bind(av, this, g.userId());   // pick up a photo changed in the menu
    }

    private void dim(int id, boolean allowed) { findViewById(id).setAlpha(allowed ? 1f : 0.5f); }

    private static String money(long cents) { return String.format(Locale.US, "%s₺%,.2f", cents < 0 ? "-" : "", Math.abs(cents) / 100.0); }

    private void renderActivity(LinearLayout list, List<LedgerEntity> rows) {
        list.removeAllViews();
        if (rows == null || rows.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(R.string.no_activity);
            t.setTextColor(getColor(R.color.on_surface_variant)); t.setTextSize(14);
            list.addView(t); return;
        }
        SimpleDateFormat f = new SimpleDateFormat("d MMM, HH:mm", Locale.getDefault());
        for (LedgerEntity e : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL); row.setPadding(0, 8, 0, 8);
            LinearLayout top = new LinearLayout(this); top.setOrientation(LinearLayout.HORIZONTAL);
            TextView name = new TextView(this); name.setText(LedgerLabels.label(e.kind));
            name.setTextColor(getColor(R.color.on_surface)); name.setTextSize(15); name.setTypeface(null, android.graphics.Typeface.BOLD);
            TextView amt = new TextView(this); amt.setText((e.amountCents >= 0 ? "+" : "") + money(e.amountCents));
            amt.setTextColor(getColor(e.amountCents >= 0 ? R.color.success : R.color.on_surface)); amt.setTextSize(15);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            top.addView(name, lp); top.addView(amt);
            TextView sub = new TextView(this); sub.setText(f.format(new Date(e.createdAt)) + " · " + (e.note == null ? "" : e.note));
            sub.setTextColor(getColor(R.color.on_surface_variant)); sub.setTextSize(12);
            row.addView(top); row.addView(sub); list.addView(row);
        }
    }
}
