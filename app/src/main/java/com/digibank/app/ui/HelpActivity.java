package com.digibank.app.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.digibank.app.R;

/** Static FAQ. No network, no data. */
public class HelpActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_help);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        LinearLayout list = findViewById(R.id.llFaq);
        int[][] faq = {
                {R.string.faq1_q, R.string.faq1_a}, {R.string.faq2_q, R.string.faq2_a}, {R.string.faq3_q, R.string.faq3_a},
                {R.string.faq4_q, R.string.faq4_a}, {R.string.faq5_q, R.string.faq5_a}, {R.string.faq6_q, R.string.faq6_a}};
        float d = getResources().getDisplayMetrics().density;
        for (int[] qa : faq) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card_white);
            Depth.card(card);
            int p = Math.round(16 * d);
            card.setPadding(p, p, p, p);
            TextView q = new TextView(this); q.setText(qa[0]); q.setTextSize(16); q.setTypeface(null, Typeface.BOLD);
            q.setTextColor(getColor(R.color.on_surface));
            TextView a = new TextView(this); a.setText(qa[1]); a.setTextSize(14); a.setTextColor(getColor(R.color.on_surface_variant));
            a.setLineSpacing(3 * d, 1f); a.setPadding(0, Math.round(6 * d), 0, 0);
            card.addView(q); card.addView(a);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(10 * d);
            list.addView(card, lp);
        }
    }
}
