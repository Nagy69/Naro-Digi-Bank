package com.digibank.app.ui;

import android.content.res.TypedArray;
import android.view.View;

import com.digibank.app.R;

/** Gives a code-built card the same soft shadow the XML cards get from the current theme (none in the glass look). */
final class Depth {
    private Depth() {}
    static void card(View v) {
        TypedArray a = v.getContext().obtainStyledAttributes(new int[]{R.attr.cardElevation});
        try { v.setElevation(a.getDimension(0, 0f)); } finally { a.recycle(); }
    }
    static void raised(View v, float dp) { v.setElevation(dp * v.getResources().getDisplayMetrics().density); }
}
