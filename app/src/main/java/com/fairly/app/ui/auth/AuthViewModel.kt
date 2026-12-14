package com.fairly.app.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fairly.app.core.security.PasswordPolicy
import com.fairly.app.data.auth.AuthRepository
import com.fairly.app.data.auth.AuthResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirm: String = "",
    val acceptedTerms: Boolean = false,
    val loading: Boolean = false,
    val showErrors: Boolean = false,
    val error: String? = null,
    val resetSent: Boolean = false,
) {
    val policy: PasswordPolicy.Result get() = PasswordPolicy.evaluate(password, email)
    val emailError: String?
        get() = if (showErrors && !PasswordPolicy.isValidEmail(email)) "Enter an email like name@example.com" else null
    val nameError: String?
        get() = if (showErrors && name.isBlank()) "Tell us what to call you" else null
    val confirmError: String?
        get() = if (confirm.isNotEmpty() && confirm != password) "Passwords don't match yet" else null
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repo: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    val isDemoMode get() = repo.isDemoMode

    fun onName(v: String) = _state.update { it.copy(name = v, error = null) }
    fun onEmail(v: String) = _state.update { it.copy(email = v.trim(), error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = v, error = null) }
    fun onConfirm(v: String) = _state.update { it.copy(confirm = v, error = null) }
    fun onTerms(v: Boolean) = _state.update { it.copy(acceptedTerms = v) }

    /** Clears form fields when switching between sign-in / sign-up so passwords don't linger. */
    fun reset() { _state.value = AuthUiState(email = _state.value.email) }

    fun signIn(onSuccess: () -> Unit) {
        val s = _state.value
        if (!PasswordPolicy.isValidEmail(s.email) || s.password.isEmpty()) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        submit({ repo.signIn(s.email, s.password.toCharArray()) }, onSuccess)
    }

    fun signUp(onSuccess: () -> Unit) {
        val s = _state.value
        val valid = s.name.isNotBlank() && PasswordPolicy.isValidEmail(s.email) &&
            s.policy.isAcceptable && s.confirm == s.password && s.acceptedTerms
        if (!valid) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        submit({ repo.signUp(s.name, s.email, s.password.toCharArray()) }, onSuccess)
    }

    fun sendReset() {
        val s = _state.value
        if (!PasswordPolicy.isValidEmail(s.email)) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        submit({ repo.sendPasswordReset(s.email) }) { _state.update { it.copy(resetSent = true) } }
    }

    private fun submit(call: suspend () -> AuthResult, onSuccess: () -> Unit) {
        if (_state.value.loading) return // ignore double taps
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = call()) {
                AuthResult.Success -> {
                    // Don't keep the password in memory any longer than needed.
                    _state.update { it.copy(loading = false, password = "", confirm = "") }
                    onSuccess()
                }
                is AuthResult.Failure -> _state.update { it.copy(loading = false, error = r.error.message) }
            }
        }
    }
}
