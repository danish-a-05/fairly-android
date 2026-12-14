package com.fairly.app.data.auth

import kotlinx.coroutines.flow.StateFlow

data class AuthUser(
    val id: String,
    val email: String,
    val displayName: String?,
    val emailVerified: Boolean,
)

/**
 * Every error message says what happened AND what to do next
 * (Nielsen #9: help users recognise, diagnose and recover from errors).
 * Sign-in failures are deliberately vague about *which* field was wrong so the
 * app never confirms whether an email address has an account.
 */
enum class AuthError(val message: String) {
    InvalidCredentials("That email and password don't match. Check for typos, or reset your password."),
    EmailInUse("There's already an account with this email. Try signing in instead."),
    WeakPassword("That password is too easy to guess. Try a longer phrase."),
    InvalidEmail("That doesn't look like an email address. Check it and try again."),
    Network("You seem to be offline. Check your connection and try again."),
    TooManyAttempts("Too many attempts. For your security, wait a few minutes and try again."),
    RequiresRecentLogin("For your security, please enter your password again."),
    Unknown("Something went wrong on our side. Please try again."),
}

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val error: AuthError) : AuthResult
}

interface AuthRepository {
    /** Null when signed out. */
    val currentUser: StateFlow<AuthUser?>

    /** True when running without Firebase (accounts live only on this phone). */
    val isDemoMode: Boolean

    suspend fun signIn(email: String, password: CharArray): AuthResult
    suspend fun signUp(name: String, email: String, password: CharArray): AuthResult
    suspend fun sendPasswordReset(email: String): AuthResult
    suspend fun sendVerificationEmail(): AuthResult
    suspend fun refreshUser(): AuthResult
    suspend fun signOut()
    suspend fun deleteAccount(password: CharArray): AuthResult
}
