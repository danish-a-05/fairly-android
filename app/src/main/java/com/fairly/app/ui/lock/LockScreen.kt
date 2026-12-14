package com.fairly.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fairly.app.core.security.AppLockManager
import com.fairly.app.core.security.BiometricAuth
import com.fairly.app.data.auth.AuthRepository
import com.fairly.app.data.settings.SettingsRepository
import com.fairly.app.ui.components.Notice
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.SecureScreen
import com.fairly.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LockViewModel @Inject constructor(
    private val lock: AppLockManager,
    private val auth: AuthRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    val name: String get() = auth.currentUser.value?.displayName?.substringBefore(' ').orEmpty()
    fun unlock() = lock.unlock()

    /** Escape hatch: sign out fully and switch off the lock, so no-one is ever stuck. */
    fun signOutInstead() = viewModelScope.launch {
        settings.setAppLock(false)
        auth.signOut()
    }
}

@Composable
fun LockScreen(vm: LockViewModel = hiltViewModel()) {
    SecureScreen()
    val activity = LocalContext.current as FragmentActivity
    var error by remember { mutableStateOf<String?>(null) }
    val title = "Unlock Fairly"
    val subtitle = "Confirm it's you to see your balances"

    fun ask() {
        if (!BiometricAuth.isAvailable(activity)) {
            error = "Fingerprint and screen lock aren't set up on this phone. Sign out and back in instead."
            return
        }
        BiometricAuth.prompt(activity, title, subtitle, onSuccess = { vm.unlock() }, onError = { error = it })
    }

    // Prompt straight away so unlocking is one touch.
    LaunchedEffect(Unit) { ask() }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Fingerprint, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(Spacing.lg))
        Text(
            if (vm.name.isNotBlank()) "Welcome back, ${vm.name}" else "Welcome back",
            style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.sm))
        Text(
            "Fairly is locked to keep your balances private.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.xl))
        error?.let { Notice(it); Spacer(Modifier.height(Spacing.md)) }
        PrimaryButton("Unlock", onClick = { error = null; ask() }, icon = Icons.Outlined.Fingerprint)
        Spacer(Modifier.height(Spacing.sm))
        TextButton(onClick = { vm.signOutInstead() }) { Text("Sign out instead") }
    }
}
