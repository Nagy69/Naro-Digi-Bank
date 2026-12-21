package com.digibank.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.digibank.app.R;
import com.digibank.app.data.db.LedgerEntity;
import com.digibank.app.data.db.UserEntity;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.Iban;
import com.digibank.app.util.Notifier;
import com.digibank.app.util.Validator;
import com.digibank.app.workflow.AppContainer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Calendar;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Money transfer by IBAN (demo): validation, limits, atomic ledger update, and an audit row. */
public class TransferViewModel extends AndroidViewModel {
    public static final long MAX_PER_TRANSFER = 5_000_000L;   // 50,000.00 TRY in kuruş
    public static final long MAX_PER_DAY = 10_000_000L;       // 100,000.00 TRY
    private static final Pattern NOTE = Pattern.compile("^[\\p{L}\\p{N} .,-]{0,40}$");

    private final AppContainer c;
    private final SecurityGateway gw = SecurityGateway.get();
    public final LiveData<Long> balance;
    public final MutableLiveData<Msg> result = new MutableLiveData<>();

    public TransferViewModel(@NonNull Application app) {
        super(app);
        c = AppContainer.get(app);
        balance = c.db.ledgerDao().balance(gw.hasSession() ? gw.userId() : "");
    }

    public String myIban() { return Iban.format(Iban.forUser(gw.userId())); }

    /** Parses "12.50" / "12,50" into kuruş, or returns -1 if it is not a positive amount with at most 2 decimals. */
    static long parseCents(String text) {
        try {
            BigDecimal a = new BigDecimal(text.trim().replace(',', '.'));
            if (a.signum() <= 0 || a.scale() > 2) return -1;
            return a.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
        } catch (Exception e) { return -1; }
    }

    /** Pure input check (no I/O). @return null when the input is acceptable, otherwise the error to show. */
    public Msg validate(String name, String iban, String amountText, String note) {
        if (!Validator.fullName(name == null ? "" : name.trim())) return new Msg(false, R.string.tr_err_name);
        if (!Iban.valid(iban)) return new Msg(false, R.string.tr_err_iban);
        if (gw.hasSession() && Iban.normalize(iban).equals(Iban.forUser(gw.userId()))) return new Msg(false, R.string.tr_err_self);
        long cents = parseCents(amountText == null ? "" : amountText);
        if (cents <= 0) return new Msg(false, R.string.tr_err_amount);
        if (cents > MAX_PER_TRANSFER) return new Msg(false, R.string.tr_err_max);
        if (note != null && !NOTE.matcher(note.trim()).matches()) return new Msg(false, R.string.tr_err_note);
        return null;
    }

    public void send(String name, String ibanRaw, String amountText, String note) {
        Msg bad = validate(name, ibanRaw, amountText, note);
        if (bad != null) { result.setValue(bad); return; }
        final String me = gw.userId();
        final String cleanName = name.trim();
        final String iban = Iban.normalize(ibanRaw);
        final String cleanNote = note == null ? "" : note.trim();
        final long cents = parseCents(amountText);
        final String senderName = AuthViewModel.displayName(getApplication()).isEmpty() ? me : AuthViewModel.displayName(getApplication());
        c.io.execute(() -> {
            final int[] outcome = {0};   // 0 external simulated, 1 internal, 2 insufficient funds, 3 over the daily limit
            try {
                c.db.runInTransaction(() -> {
                    long now = System.currentTimeMillis();
                    if (c.db.ledgerDao().balanceNow(me) < cents) { outcome[0] = 2; return; }
                    if (c.db.ledgerDao().sentSince(me, startOfDay(now)) + cents > MAX_PER_DAY) { outcome[0] = 3; return; }
                    LedgerEntity out = new LedgerEntity();
                    out.username = me; out.kind = LedgerEntity.TRANSFER_OUT; out.amountCents = -cents; out.createdAt = now;
                    out.note = cleanName + " · " + Iban.mask(iban) + (cleanNote.isEmpty() ? "" : " · " + cleanNote);
                    c.db.ledgerDao().insert(out);
                    for (UserEntity u : c.db.userDao().all()) {
                        if (!u.username.equals(me) && Iban.forUser(u.username).equals(iban)) {
                            LedgerEntity in = new LedgerEntity();
                            in.username = u.username; in.kind = LedgerEntity.TRANSFER_IN; in.amountCents = cents; in.createdAt = now;
                            in.note = senderName + (cleanNote.isEmpty() ? "" : " · " + cleanNote);
                            c.db.ledgerDao().insert(in);
                            outcome[0] = 1;
                            break;
                        }
                    }
                });
            } catch (Exception e) {
                c.audit.append(me, "TRANSFER", Iban.mask(iban), UUID.randomUUID().toString(), "ERROR_" + e.getClass().getSimpleName(), 0);
                result.postValue(new Msg(false, R.string.tr_err_failed));
                return;
            }
            String amt = String.format(Locale.US, "%,.2f", cents / 100.0);
            String tag = outcome[0] == 1 ? "OK_INTERNAL" : outcome[0] == 0 ? "OK_SIMULATED" : outcome[0] == 2 ? "DENIED_FUNDS" : "DENIED_DAILY_LIMIT";
            c.audit.append(me, "TRANSFER", Iban.mask(iban), UUID.randomUUID().toString(), tag + " " + amt + " TRY", 0);
            if (outcome[0] == 2) { result.postValue(new Msg(false, R.string.tr_err_funds)); return; }
            if (outcome[0] == 3) { result.postValue(new Msg(false, R.string.tr_err_daily)); return; }
            Notifier.notify(c.app, 12, getApplication().getString(R.string.notif_transfer_title), amt + " TRY → " + cleanName);
            result.postValue(outcome[0] == 1 ? new Msg(true, R.string.transfer_ok_internal, amt, cleanName)
                                              : new Msg(true, R.string.transfer_ok_external, amt, cleanName));
        });
    }

    private static long startOfDay(long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
