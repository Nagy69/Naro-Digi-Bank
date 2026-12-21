package com.digibank.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.digibank.app.R;
import com.digibank.app.data.db.LedgerEntity;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.Notifier;
import com.digibank.app.workflow.AppContainer;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Pay a utility bill from the wallet balance (demo: no real biller is contacted). */
public class BillViewModel extends AndroidViewModel {
    /** Bill types: display-name resources. Index is stored in the audit row, not user input. */
    public static final int[] TYPES = { R.string.bill_electricity, R.string.bill_water, R.string.bill_gas, R.string.bill_internet, R.string.bill_mobile };
    public static final long MAX_BILL = 2_000_000L;   // 20,000.00 TRY in kuruş
    private static final Pattern SUBSCRIBER = Pattern.compile("^[0-9]{6,12}$");

    private final AppContainer c;
    private final SecurityGateway gw = SecurityGateway.get();
    public final LiveData<Long> balance;
    public final MutableLiveData<Msg> result = new MutableLiveData<>();

    public BillViewModel(@NonNull Application app) {
        super(app);
        c = AppContainer.get(app);
        balance = c.db.ledgerDao().balance(gw.hasSession() ? gw.userId() : "");
    }

    /** Pure input check. @return null when acceptable, otherwise the error to show. */
    public Msg validate(int type, String subscriber, String amountText) {
        if (type < 0 || type >= TYPES.length) return new Msg(false, R.string.bill_err_type);
        if (subscriber == null || !SUBSCRIBER.matcher(subscriber.trim()).matches()) return new Msg(false, R.string.bill_err_subscriber);
        long cents = TransferViewModel.parseCents(amountText == null ? "" : amountText);
        if (cents <= 0) return new Msg(false, R.string.tr_err_amount);
        if (cents > MAX_BILL) return new Msg(false, R.string.bill_err_max);
        return null;
    }

    public void pay(int type, String subscriberRaw, String amountText) {
        Msg bad = validate(type, subscriberRaw, amountText);
        if (bad != null) { result.setValue(bad); return; }
        final String me = gw.userId();
        final String sub = subscriberRaw.trim();
        final String masked = "****" + sub.substring(sub.length() - 4);
        final long cents = TransferViewModel.parseCents(amountText);
        final String typeName = getApplication().getString(TYPES[type]);
        c.io.execute(() -> {
            final boolean[] enough = {true};
            try {
                c.db.runInTransaction(() -> {
                    if (c.db.ledgerDao().balanceNow(me) < cents) { enough[0] = false; return; }
                    LedgerEntity e = new LedgerEntity();
                    e.username = me; e.kind = LedgerEntity.BILL; e.amountCents = -cents; e.createdAt = System.currentTimeMillis();
                    e.note = typeName + " · " + masked;
                    c.db.ledgerDao().insert(e);
                });
            } catch (Exception ex) {
                c.audit.append(me, "BILL_PAY", masked, UUID.randomUUID().toString(), "ERROR_" + ex.getClass().getSimpleName(), 0);
                result.postValue(new Msg(false, R.string.tr_err_failed));
                return;
            }
            String amt = String.format(Locale.US, "%,.2f", cents / 100.0);
            c.audit.append(me, "BILL_PAY", masked, UUID.randomUUID().toString(), (enough[0] ? "OK type" + type + " " : "DENIED_FUNDS ") + amt + " TRY", 0);
            if (!enough[0]) { result.postValue(new Msg(false, R.string.tr_err_funds)); return; }
            Notifier.notify(c.app, 13, getApplication().getString(R.string.notif_bill_title), amt + " TRY · " + typeName);
            result.postValue(new Msg(true, R.string.bill_ok, amt, typeName));
        });
    }
}
