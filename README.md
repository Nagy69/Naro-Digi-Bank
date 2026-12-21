# DigiBank - SmartCity secure Android prototype (CENG 403)

Java Android app (MVVM, Room, Retrofit/OkHttp, BiometricPrompt, Fused Location, Keystore HMAC) + a dependency-free mock CityController.

## Run it
1. **Server (PC):** `cd server && javac MockCityController.java && java MockCityController 8080`
2. **Android Studio:** open this folder, let Gradle sync (JDK 17, Android SDK 34). Run on an emulator; it reaches the PC at `http://10.0.2.2:8080/` (see `Config.java`).
3. Emulator: *Extended controls > Location* -> set lat 39.9700, lon 32.7400 (matches `Config.CHARGER_LAT/LON`).
4. In the app: Register users (one per role), Sign in, then Pay -> Unlock. Staff can toggle the streetlight. The responder uses Emergency Override (verify identity first).
5. Live Security Monitor: pick a network profile (LTE / THREE_G / CONGESTED / OFFLINE) and run the stress tests (sign in as MUNICIPAL_STAFF for actuation, EMERGENCY_RESPONDER for emergency).

## Attack evidence (works without Android)
`cd tools && javac AttackSimulator.java LoadTest.java && java AttackSimulator http://localhost:8080` and `java LoadTest http://localhost:8080`.
For Burp/ZAP: set the emulator proxy to the PC (Settings > Proxy `10.0.2.2:8081` in Android Studio's emulator extended controls), intercept `POST /command`, edit `target`, resend an old request, and capture the 401/409 responses.

## Bonus (registered users + e-mail)
Edit `Config.MAIL_*` (Gmail **app password**). Register a few users, tap *Export users*. The file is written to the app's `files/txt` directory with a timestamp; `ExportWatcher` (FileObserver) e-mails it on `CLOSE_WRITE`. The e-mail subject carries the send time. View the file with Device File Explorer.

## Lint / SpotBugs / signed APK
- Lint: `./gradlew lint` -> `app/build/reports/lint-results-debug.html`. Fix at least one real finding and record before/after.
- SpotBugs: add the SpotBugs Gradle plugin or run the standalone jar on `app/build/intermediates/javac`.
- Signed APK: Build > Generate Signed Bundle/APK, or create `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword) and run `./gradlew assembleRelease`.

## Known limitations (be honest in your report)
- The Android sources have **not been compiled** by the author of this scaffold (no Android SDK available). Expect small Gradle/API fixes.
- Enrollment is demo-only: the server hands the device a shared HMAC secret over cleartext loopback. Production needs attested enrollment over pinned TLS.
- The stress test's emergency mode uses a harness that skips biometric/GPS to measure transport latency only.
- `Config.PIN_SHA256` is a placeholder; set a real pin when using HTTPS.
