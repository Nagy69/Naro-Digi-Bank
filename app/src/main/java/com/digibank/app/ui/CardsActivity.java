package com.digibank.app.ui;

import android.content.pm.ApplicationInfo;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.digibank.app.R;
import com.digibank.app.data.db.CardEntity;
import com.digibank.app.security.SecurityGateway;

import java.util.List;
import java.util.Locale;

/** "My cards": lists the user's demo online cards, or an empty state; lets the user create, freeze, test and delete them. */
public class CardsActivity extends AppCompatActivity {
    private CardsViewModel vm;
    private TextView tvResult;
    private AlertDialog detailsDialog;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable autoClose;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!SecurityGateway.get().hasSession()) { finish(); return; }
        setContentView(R.layout.activity_cards);
        vm = new ViewModelProvider(this).get(CardsViewModel.class);
        tvResult = findViewById(R.id.tvResult);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        LinearLayout list = findViewById(R.id.llCards);
        View empty = findViewById(R.id.tvEmpty);
        vm.cards.observe(this, rows -> { render(list, rows); empty.setVisibility(rows == null || rows.isEmpty() ? View.VISIBLE : View.GONE); });
        vm.result.observe(this, m -> {
            if (m == null) return;
            tvResult.setText(m.text(this));
            tvResult.setBackgroundResource(m.ok ? R.drawable.bg_banner_ok : R.drawable.bg_card_sand);
            tvResult.setVisibility(View.VISIBLE);
        });
        vm.reveal.observe(this, r -> {
            if (r == null) return;
            showDetails(r);
            vm.reveal.setValue(null);   // one-shot: the decrypted details are not kept in the ViewModel
        });
        findViewById(R.id.btnCreateCard).setOnClickListener(v -> createDialog());
    }

    private void createDialog() {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Math.round(20 * d);
        box.setPadding(p, p / 2, p, 0);
        EditText nick = new EditText(this);
        nick.setHint(R.string.cards_nickname_hint); nick.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nick.setText(R.string.cards_nickname_default);
        nick.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});
        EditText limit = new EditText(this);
        limit.setHint(R.string.cards_limit_hint); limit.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        limit.setText("1000");
        limit.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(10)});
        box.addView(nick); box.addView(limit);
        new AlertDialog.Builder(this).setTitle(R.string.cards_create_title).setView(box)
                .setPositiveButton(R.string.cards_create, (dlg, w) -> vm.create(nick.getText().toString(), limit.getText().toString()))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void showDetails(CardsViewModel.Reveal r) {
        dismissDetails();
        detailsDialog = new AlertDialog.Builder(this).setTitle(R.string.cards_details_title)
                .setMessage(getString(R.string.cards_details_body, r.pan, r.expiry, r.cvv))
                .setPositiveButton(R.string.ok, null).create();
        boolean debuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (!debuggable) detailsDialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);   // no screenshots of card data
        detailsDialog.setOnDismissListener(x -> cancelAutoClose());
        detailsDialog.show();
        autoClose = this::dismissDetails;
        handler.postDelayed(autoClose, 30_000);
    }

    private void cancelAutoClose() { if (autoClose != null) handler.removeCallbacks(autoClose); autoClose = null; }
    private void dismissDetails() { cancelAutoClose(); if (detailsDialog != null && detailsDialog.isShowing()) detailsDialog.dismiss(); detailsDialog = null; }
    @Override protected void onPause() { super.onPause(); dismissDetails(); }   // never leave card data on screen in the background

    private void render(LinearLayout list, List<CardEntity> rows) {
        list.removeAllViews();
        if (rows == null) return;
        float d = getResources().getDisplayMetrics().density;
        for (CardEntity e : rows) {
            boolean frozen = CardEntity.FROZEN.equals(e.status);
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            wlp.bottomMargin = Math.round(20 * d);

            LinearLayout face = new LinearLayout(this);
            face.setOrientation(LinearLayout.VERTICAL);
            face.setBackgroundResource(R.drawable.bg_card_burgundy);
            Depth.raised(face, 6);
            face.setAlpha(frozen ? 0.55f : 1f);
            int p = Math.round(20 * d);
            face.setPadding(p, p, p, p);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            TextView nm = text(e.nickname, 16, true, R.color.brand_sand_soft);
            TextView st = text(getString(frozen ? R.string.cards_status_frozen : R.string.cards_status_active), 11, true, R.color.brand_sand);
            top.addView(nm, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(st);
            face.addView(top);

            TextView num = text("••••  ••••  ••••  " + e.last4, 20, true, R.color.on_primary);
            num.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            nlp.topMargin = Math.round(26 * d); nlp.bottomMargin = Math.round(18 * d);
            face.addView(num, nlp);

            LinearLayout bottom = new LinearLayout(this);
            bottom.setOrientation(LinearLayout.HORIZONTAL);
            bottom.setGravity(Gravity.BOTTOM);
            LinearLayout exp = new LinearLayout(this);
            exp.setOrientation(LinearLayout.VERTICAL);
            exp.addView(text(getString(R.string.cards_valid_thru), 10, false, R.color.brand_sand));
            exp.addView(text(String.format(Locale.ROOT, "%02d/%02d", e.expMonth, e.expYear % 100), 15, true, R.color.on_primary));
            bottom.addView(exp, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            bottom.addView(text(getString(R.string.cards_online_demo), 11, true, R.color.brand_sand));
            face.addView(bottom);
            wrap.addView(face);

            TextView lim = text(getString(R.string.cards_limit, String.format(Locale.US, "₺%,.2f", e.limitCents / 100.0)), 12, false, R.color.on_surface_variant);
            lim.setPadding(Math.round(4 * d), Math.round(8 * d), 0, 0);
            wrap.addView(lim);

            LinearLayout r1 = actionRow(), r2 = actionRow();
            r1.addView(action(R.string.cards_show, v -> StepUpAuth.require(this, R.string.cards_details_title, () -> vm.revealDetails(e.id))));
            r1.addView(action(frozen ? R.string.cards_unfreeze : R.string.cards_freeze, v -> vm.setFrozen(e.id, !frozen)));
            r2.addView(action(R.string.cards_test, v -> vm.testPurchase(e.id)));
            r2.addView(action(R.string.cards_delete, v -> new AlertDialog.Builder(this)
                    .setMessage(getString(R.string.cards_delete_confirm, e.nickname))
                    .setPositiveButton(R.string.cards_delete, (dlg, w) -> vm.delete(e.id))
                    .setNegativeButton(android.R.string.cancel, null).show()));
            wrap.addView(r1); wrap.addView(r2);
            list.addView(wrap, wlp);
        }
    }

    private TextView text(String s, int sp, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(getColor(color));
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout actionRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private View action(int label, View.OnClickListener click) {
        com.google.android.material.button.MaterialButton b = new com.google.android.material.button.MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle);
        b.setText(label); b.setAllCaps(false); b.setTextColor(getColor(R.color.primary));
        b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }
}
