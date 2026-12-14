# Fairly — Security design

## Authentication

Fairly supports two authentication back-ends behind one `AuthRepository` interface,
chosen at build time:

| Mode | When | How |
|---|---|---|
| **Cloud (Firebase Authentication)** | `app/google-services.json` is present | Email + password accounts. Passwords are hashed server-side by Firebase (scrypt), with built-in brute-force throttling, short-lived ID tokens refreshed automatically, email verification and reset links. |
| **Demo (on-device)** | No Firebase config | Lets the project run straight after cloning. Accounts live only on the phone, built to the same standard (below). Clearly labelled "Demo mode" in the UI. |

### Controls in both modes

- **Strong password policy** (`PasswordPolicy`): minimum 10 characters, a mix of
  character types *or* a 16+ character passphrase, rejects common passwords and
  passwords containing the email name. Shown as a live checklist.
- **No account enumeration**: sign-in failures return one generic message; password
  reset always reports "if an account exists, a link is on its way".
- **Email verification required** before the app opens (cloud mode).
- **Re-authentication** with the password before account deletion.
- **Passwords handled as `CharArray`** and cleared after use where the API allows;
  form state is cleared after a successful submit.
- **Double-submit protection** on all auth actions.

### Demo-mode specifics (`LocalAuthRepository`, `PasswordHasher`)

- PBKDF2-HMAC-SHA256, **210,000 iterations**, 16-byte random salt per password, 256-bit key.
- Constant-time comparison (`MessageDigest.isEqual`).
- A dummy hash is computed for unknown emails so response time doesn't reveal
  whether an account exists.
- **Exponential lock-out** after 5 failed attempts (30s, 60s, 120s … up to 15 min).

## App lock

- Optional biometric / device-credential lock (`BiometricAuth`, `AppLockManager`).
- Uses `BIOMETRIC_STRONG` or device PIN on Android 11+, `BIOMETRIC_WEAK` or PIN on older versions
  (platform limitation).
- Re-locks after 30s in the background.
- Turning the lock on or off itself requires biometric confirmation.

## Platform hardening

- `FLAG_SECURE` on sign-in, sign-up and lock screens: blocks screenshots, screen
  recording and the recent-apps thumbnail.
- `android:allowBackup="false"` plus data-extraction rules that exclude all data from
  cloud backup and device-to-device transfer.
- Network security config: **HTTPS only**, system CAs only (user-installed certificates
  can't intercept traffic).
- R8 minification and resource shrinking on release builds.
- `google-services.json`, keystores and signing properties are git-ignored.

## Known limitations / next steps

- Demo-mode session flag is stored in app-private SharedPreferences. For a production
  build, encrypt local data at rest with a Keystore-backed key (e.g. Room + SQLCipher
  or Jetpack DataStore with Tink).
- Add a breached-password check (Have I Been Pwned k-anonymity API) server-side.
- Add Google Sign-In via Credential Manager and passkeys.
- Enable Firebase App Check to stop abuse of the auth API from modified clients.
