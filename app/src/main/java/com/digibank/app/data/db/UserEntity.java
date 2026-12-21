package com.digibank.app.data.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Registered user. The password is never stored: only a salted PBKDF2 hash. */
@Entity(tableName = "users", indices = {@Index(value = "username", unique = true), @Index(value = "email", unique = true)})
public class UserEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    @NonNull public String username = "";   // short handle derived from the e-mail; used as the signed userId
    public String role;
    public long createdAt;
    public String fullName;
    public String email;
    public String phone;
    public String passwordHash;             // base64(PBKDF2-HMAC-SHA256)
    public String salt;                     // base64, 16 random bytes
}
