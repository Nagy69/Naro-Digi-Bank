package com.digibank.app.ui;

import com.digibank.app.R;
import com.digibank.app.data.db.LedgerEntity;

/** Maps a ledger row kind to its display label. */
final class LedgerLabels {
    private LedgerLabels() {}
    static int label(String kind) {
        if (LedgerEntity.TOPUP.equals(kind)) return R.string.payments_added;
        if (LedgerEntity.TRANSFER_OUT.equals(kind)) return R.string.payments_transfer_out;
        if (LedgerEntity.TRANSFER_IN.equals(kind)) return R.string.payments_transfer_in;
        if (LedgerEntity.CARD.equals(kind)) return R.string.payments_card;
        if (LedgerEntity.BILL.equals(kind)) return R.string.payments_bill;
        return R.string.payments_charge;
    }
}
