package com.digibank.app.data.db;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface QueueDao {
    @Insert long insert(QueuedEntity e);
    @Query("SELECT * FROM queued WHERE userId = :userId ORDER BY id ASC") List<QueuedEntity> forUser(String userId);
    @Query("SELECT COUNT(*) FROM queued") int count();
    @Delete void delete(QueuedEntity e);
}
