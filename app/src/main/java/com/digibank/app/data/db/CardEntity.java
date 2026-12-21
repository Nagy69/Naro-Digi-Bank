package com.digibank.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A demo online card. The full number and CVV are stored only encrypted (AES-GCM, Android Keystore key). */
@Entity(tableName = "cards", indices = {@Index("username")})
public class CardEntity {
    public static final String ACTIVE = "ACTIVE", FROZEN = "FROZEN";
    @PrimaryKey(autoGenerate = true) public long id;
    @NonNull public String username = "";
    @NonNull public String nickname = "";
    @NonNull public String last4 = "";
    public int expMonth;
    public int expYear;                   // four digits
    @NonNull public String panEnc = "";
    @NonNull public String cvvEnc = "";
    public long limitCents;               // monthly spending limit
    @NonNull public String status = ACTIVE;
    public long createdAt;
}
