package com.digibank.app.ui;

import android.content.Context;

/** A user-facing result: a string resource (so it follows the chosen language) plus optional format arguments. */
public final class Msg {
    public final boolean ok;
    public final int res;
    private final Object[] args;
    public Msg(boolean ok, int res, Object... args) { this.ok = ok; this.res = res; this.args = args; }
    public String text(Context c) { return args == null || args.length == 0 ? c.getString(res) : c.getString(res, args); }
}
