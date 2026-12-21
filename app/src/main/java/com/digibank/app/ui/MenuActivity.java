package com.digibank.app.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.digibank.app.BuildConfig;
import com.digibank.app.Config;
import com.digibank.app.R;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.ProfilePhoto;
import com.digibank.app.workflow.AppContainer;

import java.util.Locale;

/** Menu: profile photo, Payments, Language, Help, Support, About. Needs a signed-in session. */
public class MenuActivity extends AppCompatActivity {
    private String uid;
    private ImageView ivAvatar;

    private final ActivityResultLauncher<PickVisualMediaRequest> picker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri == null) return;   // user cancelled
                AppContainer.get(this).io.execute(() -> {
                    boolean ok = ProfilePhoto.save(getApplicationContext(), uid, uri);
                    runOnUiThread(() -> {
                        if (isFinishing()) return;
                        ProfilePhoto.bind(ivAvatar, this, uid);
                        Toast.makeText(this, ok ? R.string.photo_saved : R.string.photo_failed, Toast.LENGTH_SHORT).show();
                    });
                });
            });

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SecurityGateway gw = SecurityGateway.get();
        if (!gw.hasSession()) { finish(); return; }
        uid = gw.userId();
        setContentView(R.layout.activity_menu);
        ivAvatar = findViewById(R.id.ivAvatar);
        ProfilePhoto.bind(ivAvatar, this, uid);

        String full = AuthViewModel.displayName(this);
        ((TextView) findViewById(R.id.tvName)).setText(full.isEmpty() ? uid : full);
        ((TextView) findViewById(R.id.tvRole)).setText(gw.role().name().replace('_', ' ').toLowerCase(Locale.ROOT) + " · " + uid);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnChoosePhoto).setOnClickListener(v -> picker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));
        findViewById(R.id.btnRemovePhoto).setOnClickListener(v -> {
            ProfilePhoto.remove(this, uid);
            ProfilePhoto.bind(ivAvatar, this, uid);
            Toast.makeText(this, R.string.photo_removed, Toast.LENGTH_SHORT).show();
        });

        LinearLayout list = findViewById(R.id.llMenu);
        row(list, R.drawable.ic_transfer, R.string.menu_transfer, R.string.menu_transfer_sub, v -> startActivity(new Intent(this, TransferActivity.class)));
        row(list, R.drawable.ic_card, R.string.menu_cards, R.string.menu_cards_sub, v -> startActivity(new Intent(this, CardsActivity.class)));
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            // Test hook, present only in debuggable builds: credits 500 TRY of demo money to the signed-in user.
            row(list, R.drawable.ic_payment, R.string.debug_add_money, R.string.debug_add_money_sub, v -> AppContainer.get(this).io.execute(() -> {
                com.digibank.app.data.db.LedgerEntity e = new com.digibank.app.data.db.LedgerEntity();
                e.username = uid; e.kind = com.digibank.app.data.db.LedgerEntity.TOPUP; e.amountCents = 50_000; e.note = "Debug top-up"; e.createdAt = System.currentTimeMillis();
                AppContainer.get(this).db.ledgerDao().insert(e);
                runOnUiThread(() -> Toast.makeText(this, "+₺500.00", Toast.LENGTH_SHORT).show());
            }));
        }
        row(list, R.drawable.ic_payment, R.string.menu_payments, R.string.menu_payments_sub, v -> startActivity(new Intent(this, PaymentsActivity.class)));
        row(list, R.drawable.ic_language, R.string.menu_language, R.string.menu_language_sub, v -> chooseLanguage());
        row(list, R.drawable.ic_info, R.string.menu_appearance, R.string.menu_appearance_sub, v -> chooseAppearance());
        row(list, R.drawable.ic_help, R.string.menu_help, R.string.menu_help_sub, v -> startActivity(new Intent(this, HelpActivity.class)));
        row(list, R.drawable.ic_mail, R.string.menu_support, R.string.menu_support_sub, v -> contactSupport());
        row(list, R.drawable.ic_info, R.string.menu_about, R.string.menu_about_sub, v -> new AlertDialog.Builder(this)
                .setTitle(R.string.about_title)
                .setMessage(getString(R.string.about_body, BuildConfig.VERSION_NAME))
                .setPositiveButton(R.string.ok, null).show());
    }

    private void chooseAppearance() {
        String[] modes = {com.digibank.app.util.ThemeMode.SYSTEM, com.digibank.app.util.ThemeMode.LIGHT,
                com.digibank.app.util.ThemeMode.DARK};
        String[] names = {getString(R.string.theme_system), getString(R.string.theme_light), getString(R.string.theme_dark)};
        int checked = java.util.Arrays.asList(modes).indexOf(com.digibank.app.util.ThemeMode.get());
        new AlertDialog.Builder(this).setTitle(R.string.appearance_title)
                .setSingleChoiceItems(names, Math.max(0, checked), (d, which) -> {
                    d.dismiss();
                    com.digibank.app.util.ThemeMode.set(this, modes[which]);
                    recreate();   // other screens rebuild themselves when they come back to the front
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void chooseLanguage() {
        String[] tags = {"en", "tr"};
        String[] names = {getString(R.string.language_en), getString(R.string.language_tr)};
        LocaleListCompat cur = AppCompatDelegate.getApplicationLocales();
        String lang = cur.isEmpty() ? Locale.getDefault().getLanguage() : cur.get(0).getLanguage();
        int checked = "tr".equals(lang) ? 1 : 0;
        new AlertDialog.Builder(this).setTitle(R.string.language_title)
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    d.dismiss();
                    // Saved by AppCompat and applied to every screen (the activities are recreated).
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tags[which]));
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    /** Opens the user's e-mail app with a prefilled draft. Nothing is sent until the user taps Send there. */
    private void contactSupport() {
        Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Config.MAIL_TO));
        i.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.support_subject));
        i.putExtra(Intent.EXTRA_TEXT, getString(R.string.support_body));
        try { startActivity(i); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, getString(R.string.support_no_mail, Config.MAIL_TO), Toast.LENGTH_LONG).show(); }
    }

    private void row(LinearLayout parent, int icon, int title, int sub, View.OnClickListener click) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card_white);
        Depth.card(row);
        int p = Math.round(16 * d);
        row.setPadding(p, p, p, p);
        row.setClickable(true); row.setFocusable(true);
        row.setOnClickListener(click);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = Math.round(10 * d);

        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        iv.setColorFilter(getColor(R.color.primary));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(iv, new LinearLayout.LayoutParams(Math.round(26 * d), Math.round(26 * d)));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this); t.setText(title); t.setTextSize(16); t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setTextColor(getColor(R.color.on_surface));
        TextView s = new TextView(this); s.setText(sub); s.setTextSize(12); s.setTextColor(getColor(R.color.on_surface_variant));
        col.addView(t); col.addView(s);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginStart(Math.round(16 * d));
        row.addView(col, clp);
        parent.addView(row, rlp);
    }
}
