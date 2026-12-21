package com.digibank.app.data.db;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Offline queue: stores the intent only. It is re-verified and re-signed (fresh nonce/timestamp) on sync. */
@Entity(tableName = "queued")
public class QueuedEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    public String type, target, payload, userId;
    public long createdAt;
}
