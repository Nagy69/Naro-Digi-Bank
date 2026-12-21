package com.digibank.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface LedgerDao {
    @Insert long insert(LedgerEntity e);
    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM ledger WHERE username = :u") LiveData<Long> balance(String u);
    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM ledger WHERE username = :u") long balanceNow(String u);
    @Query("SELECT * FROM ledger WHERE username = :u ORDER BY id DESC") LiveData<List<LedgerEntity>> all(String u);
    @Query("SELECT COALESCE(-SUM(amountCents), 0) FROM ledger WHERE username = :u AND kind = 'TRANSFER_OUT' AND createdAt >= :since") long sentSince(String u, long since);
    @Query("SELECT COALESCE(-SUM(amountCents), 0) FROM ledger WHERE username = :u AND kind = 'CARD' AND note LIKE :pat AND createdAt >= :since") long cardSpentSince(String u, String pat, long since);
    @Query("SELECT * FROM ledger WHERE username = :u ORDER BY id DESC LIMIT 8") LiveData<List<LedgerEntity>> recent(String u);
}
