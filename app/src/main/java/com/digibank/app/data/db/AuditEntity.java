package com.digibank.app.data.db;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** One row of the tamper-evident audit trail. 'hash' chains to the previous row's hash. */
@Entity(tableName = "audit")
public class AuditEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    public long ts;
    public String userId, type, target, nonce, outcome;
    public long latencyMs;
    public String prevHash, hash;
}
