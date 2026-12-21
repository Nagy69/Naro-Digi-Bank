package com.digibank.app.data.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface UserDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) long insert(UserEntity u);
    @Query("SELECT * FROM users WHERE username = :name LIMIT 1") UserEntity find(String name);
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1") UserEntity findByEmail(String email);
    @Query("UPDATE users SET passwordHash = :hash, salt = :salt WHERE id = :id") void setPassword(long id, String hash, String salt);
    @Query("SELECT * FROM users ORDER BY id ASC") List<UserEntity> all();
}
