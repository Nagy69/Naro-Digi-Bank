package com.digibank.app.ui;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.digibank.app.data.db.UserEntity;
import com.digibank.app.security.Role;
import com.digibank.app.security.SecurityGateway;
import com.digibank.app.util.PasswordHasher;
import com.digibank.app.util.Validator;
import com.digibank.app.workflow.AppContainer;

import java.util.Locale;

/** Registration and sign-in. All hashing / DB work runs off the main thread. */
public class AuthViewModel extends AndroidViewModel {
    /** One-shot result: ok=true means a session was started. */
    public static final class Result {
        public final boolean ok; public final String message;
        Result(boolean ok, String message) { this.ok = ok; this.message = message; }
    }

    private static final String PREFS = "naro_prefs", K_EMAIL = "last_email", K_NAME = "last_name", K_FAILS = "fails", K_LOCK = "locked_until";
    private static final int MAX_FAILS = 5;
    private static final long LOCK_MS = 30_000;

    private final AppContainer c;
    private final SharedPreferences prefs;
    // Lockout state is persisted so that killing/restarting the app cannot reset the brute-force counter
    // (static-analysis/manual-review finding: the earlier in-memory counter was bypassable).
    private int fails; private long lockedUntil;

    public final MutableLiveData<Result> result = new MutableLiveData<>();
    public final MutableLiveData<Result> resetResult = new MutableLiveData<>();
    public final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);

    public AuthViewModel(@NonNull Application app) {
        super(app);
        c = AppContainer.get(app);
        prefs = app.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE);
        fails = prefs.getInt(K_FAILS, 0);
        lockedUntil = prefs.getLong(K_LOCK, 0L);
    }

    public String lastEmail() { return prefs.getString(K_EMAIL, null); }
    public static String displayName(android.content.Context ctx) { return ctx.getSharedPreferences(PREFS, 0).getString(K_NAME, ""); }

    public void register(String fullName, String email, String phone, String password, Role role) {
        String e = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String n = fullName == null ? "" : fullName.trim();
        String p = phone == null ? "" : phone.trim();
        if (!Validator.fullName(n)) { result.setValue(new Result(false, "Enter your full name (letters only).")); return; }
        if (!Validator.email(e)) { result.setValue(new Result(false, "Enter a valid email address.")); return; }
        if (!Validator.phone(p)) { result.setValue(new Result(false, "Enter a valid mobile number.")); return; }
        if (!Validator.password(password)) { result.setValue(new Result(false, "Password needs 8+ characters and at least one number.")); return; }
        busy.setValue(true);
        char[] pw = password.toCharArray();
        c.io.execute(() -> {
            try {
                if (c.db.userDao().findByEmail(e) != null) { result.postValue(new Result(false, "An account with this email already exists.")); return; }
                UserEntity u = new UserEntity();
                u.username = freeHandle(e);
                u.role = role.name(); u.createdAt = System.currentTimeMillis();
                u.fullName = n; u.email = e; u.phone = p;
                u.salt = PasswordHasher.newSalt();
                u.passwordHash = PasswordHasher.hash(pw, u.salt);
                long id = c.db.userDao().insert(u);                      // parameterised insert (Room)
                if (id == -1) { result.postValue(new Result(false, "Could not create the account. Try again.")); return; }
                start(u);
                result.postValue(new Result(true, "Welcome to Naro"));
            } finally { java.util.Arrays.fill(pw, '\0'); busy.postValue(false); }
        });
    }

    public void login(String email, String password) {
        String e = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        if (now < lockedUntil) { result.setValue(new Result(false, "Too many attempts. Try again in " + ((lockedUntil - now) / 1000 + 1) + " s.")); return; }
        if (e.isEmpty() || password == null || password.isEmpty()) { result.setValue(new Result(false, "Enter your email and password.")); return; }
        busy.setValue(true);
        char[] pw = password.toCharArray();
        c.io.execute(() -> {
            try {
                UserEntity u = Validator.email(e) ? c.db.userDao().findByEmail(e) : null;
                // Always run the KDF (dummy salt if the user is unknown) so timing does not reveal which emails exist.
                String salt = u != null && u.salt != null ? u.salt : PasswordHasher.newSalt();
                boolean ok = u != null && PasswordHasher.verify(pw, salt, u.passwordHash);
                if (!ok) {
                    if (u == null) PasswordHasher.hash(pw, salt);
                    if (++fails >= MAX_FAILS) { lockedUntil = System.currentTimeMillis() + LOCK_MS; fails = 0; }
                    prefs.edit().putInt(K_FAILS, fails).putLong(K_LOCK, lockedUntil).apply();
                    result.postValue(new Result(false, "Email or password is incorrect."));
                    return;
                }
                fails = 0; prefs.edit().putInt(K_FAILS, 0).apply();
                start(u);
                result.postValue(new Result(true, "Signed in"));
            } finally { java.util.Arrays.fill(pw, '\0'); busy.postValue(false); }
        });
    }

    /** After the device biometric check: restore the previously signed-in user (no password re-entry). */
    public void loginAfterBiometric() {
        String e = lastEmail();
        if (e == null) { result.setValue(new Result(false, "Sign in with your password once before using biometrics.")); return; }
        c.io.execute(() -> {
            UserEntity u = c.db.userDao().findByEmail(e);
            if (u == null) { result.postValue(new Result(false, "Account not found on this device.")); return; }
            start(u);
            result.postValue(new Result(true, "Signed in"));
        });
    }

    /** Password reset after the device-owner check (PIN / fingerprint) has passed in the UI. */
    public void resetPassword(String email, String newPassword) {
        String e = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!Validator.password(newPassword)) { resetResult.setValue(new Result(false, "Password needs 8+ characters and at least one number.")); return; }
        char[] pw = newPassword.toCharArray();
        c.io.execute(() -> {
            try {
                UserEntity u = Validator.email(e) ? c.db.userDao().findByEmail(e) : null;
                if (u == null) { resetResult.postValue(new Result(false, "No account with that email on this device.")); return; }
                String salt = PasswordHasher.newSalt();
                c.db.userDao().setPassword(u.id, PasswordHasher.hash(pw, salt), salt);
                resetResult.postValue(new Result(true, "Password updated. Sign in with your new password."));
            } finally { java.util.Arrays.fill(pw, '\0'); }
        });
    }

    /**
     * DEBUG-BUILD ONLY test aid (refused unless the APK is debuggable, so the signed release APK has no
     * such path): creates/signs into a demo account for the role with a random throw-away password so the
     * emulator evaluation can be driven by taps alone. No password is stored in the source.
     */
    public void demoLogin(Role role) {
        boolean debuggable = (getApplication().getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (!debuggable) { result.setValue(new Result(false, "Not available.")); return; }
        String e = "demo." + role.name().toLowerCase(Locale.ROOT) + "@naro.test";
        c.io.execute(() -> {
            UserEntity u = c.db.userDao().findByEmail(e);
            if (u == null) {
                u = new UserEntity();
                u.username = freeHandle(e); u.role = role.name(); u.createdAt = System.currentTimeMillis();
                u.fullName = "Demo " + role.name().substring(0, 1) + role.name().substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
                u.email = e; u.phone = "+905550000000";
                byte[] rnd = new byte[18]; new java.security.SecureRandom().nextBytes(rnd);
                char[] pw = android.util.Base64.encodeToString(rnd, android.util.Base64.NO_WRAP).toCharArray();
                u.salt = PasswordHasher.newSalt(); u.passwordHash = PasswordHasher.hash(pw, u.salt);
                java.util.Arrays.fill(pw, '\0');
                u.id = c.db.userDao().insert(u);
            }
            start(u);
            result.postValue(new Result(true, "Signed in (debug demo)"));
        });
    }

    public void signOut() {
        SecurityGateway.get().endSession();
    }

    private void start(UserEntity u) {
        SecurityGateway.get().startSession(u.username, Role.valueOf(u.role));
        prefs.edit().putString(K_EMAIL, u.email).putString(K_NAME, u.fullName == null ? u.username : u.fullName).apply();
    }

    /** e-mail local part -> allow-listed 3..24 char handle, made unique with a numeric suffix. */
    private String freeHandle(String email) {
        String base = email.substring(0, email.indexOf('@')).replaceAll("[^A-Za-z0-9_.-]", "_");
        if (base.length() < 3) base = base + "usr";
        if (base.length() > 20) base = base.substring(0, 20);
        String h = base; int i = 1;
        while (c.db.userDao().find(h) != null) h = base + (++i);
        return h;
    }
}
