package com.fairly.app.data.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Cloud accounts via Firebase Authentication. Firebase handles the hard parts:
 * server-side password hashing (scrypt), brute-force throttling, short-lived ID
 * tokens refreshed automatically, and email verification / reset links.
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : AuthRepository {

    private val _user = MutableStateFlow(auth.currentUser?.toAuthUser())
    override val currentUser: StateFlow<AuthUser?> = _user.asStateFlow()
    override val isDemoMode = false

    init {
        auth.addAuthStateListener { _user.value = it.currentUser?.toAuthUser() }
    }

    override suspend fun signIn(email: String, password: CharArray): AuthResult = guard {
        auth.signInWithEmailAndPassword(email.trim(), String(password)).await()
    }

    override suspend fun signUp(name: String, email: String, password: CharArray): AuthResult = guard {
        val result = auth.createUserWithEmailAndPassword(email.trim(), String(password)).await()
        val user = result.user ?: error("No user returned")
        user.updateProfile(
            UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
        ).await()
        user.sendEmailVerification().await()
        _user.value = user.toAuthUser()
    }

    override suspend fun sendPasswordReset(email: String): AuthResult {
        val result = guard { auth.sendPasswordResetEmail(email.trim()).await() }
        // Never reveal whether the address has an account: report success for
        // anything except a connection problem.
        return if (result is AuthResult.Failure && result.error == AuthError.Network) result
        else AuthResult.Success
    }

    override suspend fun sendVerificationEmail(): AuthResult = guard {
        auth.currentUser?.sendEmailVerification()?.await()
    }

    override suspend fun refreshUser(): AuthResult = guard {
        auth.currentUser?.reload()?.await()
        _user.value = auth.currentUser?.toAuthUser()
    }

    override suspend fun signOut() {
        auth.signOut()
    }

    override suspend fun deleteAccount(password: CharArray): AuthResult = guard {
        val user = auth.currentUser ?: error("Not signed in")
        val email = user.email ?: error("No email")
        // Destructive action: require the password again, not just an old session.
        user.reauthenticate(EmailAuthProvider.getCredential(email, String(password))).await()
        user.delete().await()
    }

    private suspend fun guard(block: suspend () -> Unit): AuthResult = try {
        block()
        AuthResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AuthResult.Failure(map(e))
    }

    private fun map(e: Exception): AuthError = when (e) {
        is FirebaseAuthWeakPasswordException -> AuthError.WeakPassword
        is FirebaseAuthUserCollisionException -> AuthError.EmailInUse
        is FirebaseAuthRecentLoginRequiredException -> AuthError.RequiresRecentLogin
        is FirebaseAuthInvalidUserException -> AuthError.InvalidCredentials
        is FirebaseAuthInvalidCredentialsException ->
            if (e.errorCode == "ERROR_INVALID_EMAIL") AuthError.InvalidEmail
            else AuthError.InvalidCredentials
        is FirebaseTooManyRequestsException -> AuthError.TooManyAttempts
        is FirebaseNetworkException -> AuthError.Network
        else -> AuthError.Unknown
    }

    private fun FirebaseUser.toAuthUser() = AuthUser(
        id = uid,
        email = email.orEmpty(),
        displayName = displayName,
        emailVerified = isEmailVerified,
    )
}
