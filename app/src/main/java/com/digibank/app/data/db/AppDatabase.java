package com.digibank.app.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

@Database(entities = {AuditEntity.class, QueuedEntity.class, UserEntity.class, LedgerEntity.class, CardEntity.class}, version = 4, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    public abstract AuditDao auditDao();
    public abstract QueueDao queueDao();
    public abstract UserDao userDao();
    public abstract LedgerDao ledgerDao();
    public abstract CardDao cardDao();

    private static volatile AppDatabase I;

    /** Adds the profile + credential columns; keeps the existing (append-only) audit rows intact. */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE users ADD COLUMN fullName TEXT");
            db.execSQL("ALTER TABLE users ADD COLUMN email TEXT");
            db.execSQL("ALTER TABLE users ADD COLUMN phone TEXT");
            db.execSQL("ALTER TABLE users ADD COLUMN passwordHash TEXT");
            db.execSQL("ALTER TABLE users ADD COLUMN salt TEXT");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_users_email ON users(email)");
        }
    };

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `ledger` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`username` TEXT NOT NULL, `kind` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_username` ON `ledger` (`username`)");
        }
    };

    /** Adds the cards table. Existing audit, user and ledger rows are untouched. */
    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`username` TEXT NOT NULL, `nickname` TEXT NOT NULL, `last4` TEXT NOT NULL, `expMonth` INTEGER NOT NULL, "
                    + "`expYear` INTEGER NOT NULL, `panEnc` TEXT NOT NULL, `cvvEnc` TEXT NOT NULL, `limitCents` INTEGER NOT NULL, "
                    + "`status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_cards_username` ON `cards` (`username`)");
        }
    };

    public static AppDatabase get(Context ctx) {
        if (I == null) {
            synchronized (AppDatabase.class) {
                if (I == null) {
                    I = Room.databaseBuilder(ctx.getApplicationContext(), AppDatabase.class, "digibank.db")
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                            .addCallback(new Callback() {
                                @Override public void onCreate(@NonNull SupportSQLiteDatabase db) {
                                    // DB-level immutability: even buggy/malicious app code cannot edit or delete audit rows.
                                    db.execSQL("CREATE TRIGGER IF NOT EXISTS audit_no_update BEFORE UPDATE ON audit "
                                            + "BEGIN SELECT RAISE(ABORT, 'audit trail is append-only'); END");
                                    db.execSQL("CREATE TRIGGER IF NOT EXISTS audit_no_delete BEFORE DELETE ON audit "
                                            + "BEGIN SELECT RAISE(ABORT, 'audit trail is append-only'); END");
                                }
                            }).build();
                }
            }
        }
        return I;
    }
}
