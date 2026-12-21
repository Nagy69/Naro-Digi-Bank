package com.digibank.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

/** Append-only DAO: deliberately NO @Update / @Delete. All queries are parameterised by Room. */
@Dao
public interface AuditDao {
    @Insert long insert(AuditEntity e);
    @Query("SELECT * FROM audit ORDER BY id DESC LIMIT 100") LiveData<List<AuditEntity>> recent();
    @Query("SELECT * FROM audit ORDER BY id DESC LIMIT 1") AuditEntity last();
    @Query("SELECT * FROM audit ORDER BY id ASC") List<AuditEntity> all();
}
