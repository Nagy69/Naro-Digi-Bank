package com.digibank.app.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.digibank.app.R;
import com.digibank.app.data.db.CardEntity;
import com.digibank.app.data.db.LedgerEntity;
import com.digibank.app.security.CardCrypto;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.workflow.AppContainer;

import java.security.SecureRandom;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Demo online cards. Numbers use the fictitious prefix 9999 (no real card network), so they cannot work at any real shop.
 * Full number and CVV are encrypted at rest and decrypted only on request (after step-up authentication in the UI).
 */
public class CardsViewModel extends AndroidViewModel {
    public static final int MAX_CARDS = 3;
    public static final long PURCHASE_CENTS = 2500;   // the demo "Demo Shop" test purchase: 25.00 TRY
    private static final Pattern NICK = Pattern.compile("^[\\p{L}\\p{N} ]{2,24}$");
    private static final SecureRandom RNG = new SecureRandom();

    /** Decrypted card details, handed to the UI for a short time only. */
    public static final class Reveal {
        public final String pan, expiry, cvv;
        Reveal(String pan, String expiry, String cvv) { this.pan = pan; this.expiry = expiry; this.cvv = cvv; }
    }

    private final AppContainer c;
    private final SecurityGateway gw = SecurityGateway.get();
    public final LiveData<List<CardEntity>> cards;
    public final MutableLiveData<Msg> result = new MutableLiveData<>();
    public final MutableLiveData<Reveal> reveal = new MutableLiveData<>();

    public CardsViewModel(@NonNull Application app) {
        super(app);
        c = AppContainer.get(app);
        cards = c.db.cardDao().forUser(gw.hasSession() ? gw.userId() : "");
    }

    public void create(String nickname, String limitText) {
        String nick = nickname == null ? "" : nickname.trim();
        if (!NICK.matcher(nick).matches()) { result.setValue(new Msg(false, R.string.cards_err_name)); return; }
        long limit = TransferViewModel.parseCents(limitText == null ? "" : limitText);
        if (limit < 100 || limit > TransferViewModel.MAX_PER_TRANSFER) { result.setValue(new Msg(false, R.string.cards_err_limit)); return; }
        final String me = gw.userId();
        c.io.execute(() -> {
            try {
                if (c.db.cardDao().count(me) >= MAX_CARDS) { result.postValue(new Msg(false, R.string.cards_err_max)); return; }
                StringBuilder pan = new StringBuilder("9999");
                for (int i = 0; i < 11; i++) pan.append(RNG.nextInt(10));
                pan.append(luhnCheckDigit(pan.toString()));
                String cvv = String.format(Locale.ROOT, "%03d", RNG.nextInt(1000));
                Calendar exp = Calendar.getInstance();
                exp.add(Calendar.YEAR, 3);
                CardEntity e = new CardEntity();
                e.username = me; e.nickname = nick; e.last4 = pan.substring(12);
                e.expMonth = exp.get(Calendar.MONTH) + 1; e.expYear = exp.get(Calendar.YEAR);
                e.panEnc = CardCrypto.encrypt(pan.toString()); e.cvvEnc = CardCrypto.encrypt(cvv);
                e.limitCents = limit; e.status = CardEntity.ACTIVE; e.createdAt = System.currentTimeMillis();
                long id = c.db.cardDao().insert(e);
                c.audit.append(me, "CARD_CREATE", "card-" + e.last4, UUID.randomUUID().toString(), "OK id=" + id, 0);
                result.postValue(new Msg(true, R.string.cards_created));
            } catch (Exception ex) {
                c.audit.append(me, "CARD_CREATE", "card", UUID.randomUUID().toString(), "ERROR_" + ex.getClass().getSimpleName(), 0);
                result.postValue(new Msg(false, R.string.tr_err_failed));
            }
        });
    }

    public void setFrozen(long id, boolean frozen) {
        final String me = gw.userId();
        c.io.execute(() -> {
            CardEntity e = c.db.cardDao().find(id, me);
            if (e == null) { result.postValue(new Msg(false, R.string.card_not_found)); return; }
            c.db.cardDao().setStatus(id, me, frozen ? CardEntity.FROZEN : CardEntity.ACTIVE);
            c.audit.append(me, frozen ? "CARD_FREEZE" : "CARD_UNFREEZE", "card-" + e.last4, UUID.randomUUID().toString(), "OK", 0);
            result.postValue(new Msg(true, frozen ? R.string.cards_frozen_msg : R.string.cards_unfrozen_msg));
        });
    }

    public void delete(long id) {
        final String me = gw.userId();
        c.io.execute(() -> {
            CardEntity e = c.db.cardDao().find(id, me);
            if (e == null) { result.postValue(new Msg(false, R.string.card_not_found)); return; }
            c.db.cardDao().delete(id, me);
            c.audit.append(me, "CARD_DELETE", "card-" + e.last4, UUID.randomUUID().toString(), "OK", 0);
            result.postValue(new Msg(true, R.string.cards_deleted));
        });
    }

    /** Decrypts the card details. The caller must have passed step-up authentication first. */
    public void revealDetails(long id) {
        final String me = gw.userId();
        c.io.execute(() -> {
            CardEntity e = c.db.cardDao().find(id, me);
            if (e == null) { result.postValue(new Msg(false, R.string.card_not_found)); return; }
            try {
                String pan = CardCrypto.decrypt(e.panEnc), cvv = CardCrypto.decrypt(e.cvvEnc);
                c.audit.append(me, "CARD_REVEAL", "card-" + e.last4, UUID.randomUUID().toString(), "OK", 0);
                reveal.postValue(new Reveal(spaced(pan), String.format(Locale.ROOT, "%02d/%02d", e.expMonth, e.expYear % 100), cvv));
            } catch (Exception ex) {
                result.postValue(new Msg(false, R.string.tr_err_failed));
            }
        });
    }

    /** Demo merchant: charges 25.00 TRY if the card is active, inside its monthly limit, and the balance covers it. */
    public void testPurchase(long id) {
        final String me = gw.userId();
        c.io.execute(() -> {
            CardEntity e = c.db.cardDao().find(id, me);
            if (e == null) { result.postValue(new Msg(false, R.string.card_not_found)); return; }
            final int[] outcome = {0};   // 0 ok, 1 frozen, 2 over limit, 3 no funds
            c.db.runInTransaction(() -> {
                if (!CardEntity.ACTIVE.equals(e.status)) { outcome[0] = 1; return; }
                if (c.db.ledgerDao().cardSpentSince(me, "%[c" + id + "]", monthStart()) + PURCHASE_CENTS > e.limitCents) { outcome[0] = 2; return; }
                if (c.db.ledgerDao().balanceNow(me) < PURCHASE_CENTS) { outcome[0] = 3; return; }
                LedgerEntity row = new LedgerEntity();
                row.username = me; row.kind = LedgerEntity.CARD; row.amountCents = -PURCHASE_CENTS; row.createdAt = System.currentTimeMillis();
                row.note = "Demo Shop · •••• " + e.last4 + " [c" + id + "]";
                c.db.ledgerDao().insert(row);
            });
            String[] tags = {"OK", "DECLINED_FROZEN", "DECLINED_LIMIT", "DECLINED_FUNDS"};
            c.audit.append(me, "CARD_PURCHASE", "card-" + e.last4, UUID.randomUUID().toString(), tags[outcome[0]], 0);
            switch (outcome[0]) {
                case 0: result.postValue(new Msg(true, R.string.purchase_ok, "25.00", "•••• " + e.last4)); break;
                case 1: result.postValue(new Msg(false, R.string.purchase_err_frozen)); break;
                case 2: result.postValue(new Msg(false, R.string.purchase_err_limit)); break;
                default: result.postValue(new Msg(false, R.string.purchase_err_funds));
            }
        });
    }

    private static long monthStart() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    static String spaced(String pan) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pan.length(); i += 4) { if (i > 0) sb.append(' '); sb.append(pan, i, Math.min(pan.length(), i + 4)); }
        return sb.toString();
    }

    /** Luhn check digit for a 15-digit prefix. */
    static int luhnCheckDigit(String body) {
        int sum = 0;
        for (int i = body.length() - 1, pos = 0; i >= 0; i--, pos++) {
            int d = body.charAt(i) - '0';
            if (pos % 2 == 0) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
        }
        return (10 - sum % 10) % 10;
    }
}
