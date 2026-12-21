package com.digibank.app.ui;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.digibank.app.R;
import com.digibank.app.data.net.NetworkSimulator;
import com.digibank.app.util.Telemetry;

/** Live Security Monitor: telemetry KPIs, audit feed (RecyclerView.Adapter), stress/verification tools. */
public class MonitorActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_monitor);
        MonitorViewModel vm = new ViewModelProvider(this).get(MonitorViewModel.class);

        RecyclerView rv = findViewById(R.id.rvAudit);
        AuditAdapter adapter = new AuditAdapter();
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);
        vm.audit.observe(this, adapter::submit);

        Spinner sp = findViewById(R.id.spProfile);
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, NetworkSimulator.Profile.values()));

        TextView kpi = findViewById(R.id.tvKpi), stress = findViewById(R.id.tvStress);
        Telemetry t = Telemetry.get();
        Runnable refresh = () -> kpi.setText("last=" + t.lastLatencyMs.getValue() + " ms  p95=" + t.p95Ms.getValue()
                + " ms  status=" + t.lastStatus.getValue() + "  intrusions=" + t.intrusionAlerts.getValue());
        t.lastLatencyMs.observe(this, v -> refresh.run());
        t.p95Ms.observe(this, v -> refresh.run());
        t.intrusionAlerts.observe(this, v -> refresh.run());
        vm.result.observe(this, stress::setText);

        findViewById(R.id.btnStressNormal).setOnClickListener(v -> vm.stress((NetworkSimulator.Profile) sp.getSelectedItem(), false, 200, 16));
        findViewById(R.id.btnStressEm).setOnClickListener(v -> vm.stress((NetworkSimulator.Profile) sp.getSelectedItem(), true, 400, 16));
        findViewById(R.id.btnVerify).setOnClickListener(v -> vm.verifyChain());
    }
}
