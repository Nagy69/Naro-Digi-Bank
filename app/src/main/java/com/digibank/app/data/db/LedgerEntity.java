package com.digibank.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** One wallet movement. Money is kept as integer kuruş (no floating point); balance = SUM(amountCents). */
@Entity(tableName = "ledger", indices = {@Index("username")})
public class LedgerEntity {
    public static final String TOPUP = "TOPUP", CHARGE = "CHARGE", TRANSFER_OUT = "TRANSFER_OUT", TRANSFER_IN = "TRANSFER_IN", CARD = "CARD", BILL = "BILL";
    @PrimaryKey(autoGenerate = true) public long id;
    @NonNull public String username = "";
    @NonNull public String kind = "";
    public long amountCents;          // signed: + top-up, - charge
    public String note;
    public long createdAt;
}
