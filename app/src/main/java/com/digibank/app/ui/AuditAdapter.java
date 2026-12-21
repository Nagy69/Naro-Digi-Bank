package com.digibank.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.digibank.app.R;
import com.digibank.app.data.db.AuditEntity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Binds audit rows to the live RecyclerView feed. */
public class AuditAdapter extends RecyclerView.Adapter<AuditAdapter.VH> {
    private final List<AuditEntity> rows = new ArrayList<>();
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss", Locale.US);

    public void submit(List<AuditEntity> list) { rows.clear(); rows.addAll(list); notifyDataSetChanged(); }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_audit, p, false));
    }
    @Override public void onBindViewHolder(@NonNull VH h, int i) {
        AuditEntity e = rows.get(i);
        h.l1.setText(fmt.format(new Date(e.ts)) + "  " + e.type + " -> " + e.outcome + "  (" + e.latencyMs + " ms)");
        h.l2.setText("user=" + e.userId + " target=" + e.target + " nonce=" + e.nonce.substring(0, Math.min(8, e.nonce.length()))
                + " hash=" + e.hash.substring(0, 10));
    }
    @Override public int getItemCount() { return rows.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView l1, l2;
        VH(View v) { super(v); l1 = v.findViewById(R.id.tvLine1); l2 = v.findViewById(R.id.tvLine2); }
    }
}
