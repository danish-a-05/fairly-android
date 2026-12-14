package com.fairly.app.data.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.fairly.app.core.security.PasswordHasher
import com.fairly.app.core.security.PasswordPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * On-device accounts used when Firebase isn't configured, so the app is fully usable
 * straight after cloning. Still built to a proper standard:
 *  - passwords stored only as salted PBKDF2 hashes (see [PasswordHasher])
 *  - exponential lock-out after repeated wrong passwords
 *  - a uniform delay on failure so timing doesn't reveal which accounts exist
 *  - the session lives in app-private storage excluded from backups
 *
 * It is labelled "demo mode" in the UI because accounts can't be recovered or synced.
 */
class LocalAuthRepository(context: Context) : AuthRepository {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("fairly_local_auth", Context.MODE_PRIVATE)

    private val _user = MutableStateFlow(loadSession())
    override val currentUser: StateFlow<AuthUser?> = _user.asStateFlow()
    override val isDemoMode = true

    override suspend fun signIn(email: String, password: CharArray): AuthResult =
        withContext(Dispatchers.Default) {
            val key = email.trim().lowercase()
            val lockedFor = lockRemainingMs(key)
            if (lockedFor > 0) return@withContext AuthResult.Failure(AuthError.TooManyAttempts)

            val record = prefs.getString("acct:$key", null)
            // Hash even when the account doesn't exist so both paths take the same time.
            val ok = if (record == null) {
                PasswordHasher.verify(password, DUMMY_HASH); false
            } else {
                PasswordHasher.verify(password, record.split('|')[2])
            }
            password.fill('\u0000')

            if (!ok) {
                registerFailure(key)
                delay(400)
                return@withContext AuthResult.Failure(AuthError.InvalidCredentials)
            }
            prefs.edit { remove("fail:$key"); remove("lock:$key"); putString(SESSION, key) }
            _user.value = loadSession()
            AuthResult.Success
        }

    override suspend fun signUp(name: String, email: String, password: CharArray): AuthResult =
        withContext(Dispatchers.Default) {
            val key = email.trim().lowercase()
            if (!PasswordPolicy.isValidEmail(key)) return@withContext AuthResult.Failure(AuthError.InvalidEmail)
            if (!PasswordPolicy.evaluate(String(password), key).isAcceptable) {
                return@withContext AuthResult.Failure(AuthError.WeakPassword)
            }
            if (prefs.contains("acct:$key")) return@withContext AuthResult.Failure(AuthError.EmailInUse)

            val hash = PasswordHasher.hash(password)
            password.fill('\u0000')
            val id = UUID.randomUUID().toString()
            val safeName = name.trim().replace("|", " ")
            prefs.edit {
                putString("acct:$key", "$id|$safeName|$hash")
                putString(SESSION, key)
            }
            _user.value = loadSession()
            AuthResult.Success
        }

    // No email server in demo mode; report success without revealing anything.
    override suspend fun sendPasswordReset(email: String): AuthResult = AuthResult.Success
    override suspend fun sendVerificationEmail(): AuthResult = AuthResult.Success
    override suspend fun refreshUser(): AuthResult = AuthResult.Success

    override suspend fun signOut() {
        prefs.edit { remove(SESSION) }
        _user.value = null
    }

    override suspend fun deleteAccount(password: CharArray): AuthResult =
        withContext(Dispatchers.Default) {
            val key = prefs.getString(SESSION, null)
                ?: return@withContext AuthResult.Failure(AuthError.Unknown)
            val record = prefs.getString("acct:$key", null)
                ?: return@withContext AuthResult.Failure(AuthError.Unknown)
            val ok = PasswordHasher.verify(password, record.split('|')[2])
            password.fill('\u0000')
            if (!ok) return@withContext AuthResult.Failure(AuthError.InvalidCredentials)
            prefs.edit { remove("acct:$key"); remove(SESSION) }
            _user.value = null
            AuthResult.Success
        }

    private fun loadSession(): AuthUser? {
        val key = prefs.getString(SESSION, null) ?: return null
        val parts = prefs.getString("acct:$key", null)?.split('|') ?: return null
        if (parts.size < 3) return null
        return AuthUser(id = parts[0], email = key, displayName = parts[1], emailVerified = true)
    }

    private fun lockRemainingMs(key: String): Long =
        (prefs.getLong("lock:$key", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    private fun registerFailure(key: String) {
        val fails = prefs.getInt("fail:$key", 0) + 1
        prefs.edit {
            putInt("fail:$key", fails)
            if (fails >= MAX_ATTEMPTS) {
                // 30s, 60s, 120s ... capped at 15 minutes.
                val shift = (fails - MAX_ATTEMPTS).coerceAtMost(5)
                val lockMs = (30_000L shl shift).coerceAtMost(15 * 60_000L)
                putLong("lock:$key", System.currentTimeMillis() + lockMs)
            }
        }
    }

    private companion object {
        const val SESSION = "session"
        const val MAX_ATTEMPTS = 5
        val DUMMY_HASH: String by lazy { PasswordHasher.hash("not-a-real-password".toCharArray()) }
    }
}
