package com.fairly.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fairly.app.data.auth.AuthRepository
import com.fairly.app.data.auth.AuthResult
import com.fairly.app.ui.components.Notice
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.SecondaryButton
import com.fairly.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VerifyEmailViewModel @Inject constructor(private val repo: AuthRepository) : ViewModel() {
    val email: String get() = repo.currentUser.value?.email.orEmpty()

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    fun checkAgain() = viewModelScope.launch {
        _busy.value = true
        val r = repo.refreshUser()
        _busy.value = false
        // If verified, RootViewModel moves on automatically; otherwise explain why not.
        if (repo.currentUser.value?.emailVerified != true) {
            _message.value = if (r is AuthResult.Failure) r.error.message
            else "Not verified yet. Tap the link in the email, then try again."
        }
    }

    fun resend() = viewModelScope.launch {
        val r = repo.sendVerificationEmail()
        _message.value = if (r is AuthResult.Failure) r.error.message else "Sent. Check your inbox (and spam)."
    }

    fun signOut() = viewModelScope.launch { repo.signOut() }
}

@Composable
fun VerifyEmailScreen(vm: VerifyEmailViewModel = hiltViewModel()) {
    val message by vm.message.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(Spacing.lg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Outlined.MarkEmailUnread, null,
            Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(Spacing.lg))
        Text("Confirm your email", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(Spacing.sm))
        Text(
            "We sent a link to ${vm.email}. Confirming it keeps your account recoverable if you ever lose your phone.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.xl))
        message?.let {
            Notice(it)
            Spacer(Modifier.height(Spacing.md))
        }
        PrimaryButton("I've confirmed it", onClick = { vm.checkAgain() }, loading = busy)
        Spacer(Modifier.height(Spacing.sm))
        SecondaryButton("Send the email again", onClick = { vm.resend() })
        Spacer(Modifier.height(Spacing.sm))
        TextButton(onClick = { vm.signOut() }) { Text("Use a different account") }
    }
}
