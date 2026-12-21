package com.digibank.app.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

/** Every query is scoped by username, so one user can never read or change another user's card by id. */
@Dao
public interface CardDao {
    @Insert long insert(CardEntity c);
    @Query("SELECT * FROM cards WHERE username = :u ORDER BY id DESC") LiveData<List<CardEntity>> forUser(String u);
    @Query("SELECT COUNT(*) FROM cards WHERE username = :u") int count(String u);
    @Query("SELECT * FROM cards WHERE id = :id AND username = :u LIMIT 1") CardEntity find(long id, String u);
    @Query("UPDATE cards SET status = :s WHERE id = :id AND username = :u") void setStatus(long id, String u, String s);
    @Query("DELETE FROM cards WHERE id = :id AND username = :u") void delete(long id, String u);
}
