package com.fairly.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Euro
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.fairly.app.BuildConfig
import com.fairly.app.core.security.AppLockManager
import com.fairly.app.core.security.BiometricAuth
import com.fairly.app.data.auth.AuthRepository
import com.fairly.app.data.auth.AuthResult
import com.fairly.app.data.model.Person
import com.fairly.app.data.settings.AppSettings
import com.fairly.app.data.settings.SettingsRepository
import com.fairly.app.data.settings.ThemeMode
import com.fairly.app.ui.components.Avatar
import com.fairly.app.ui.components.ConfirmDialog
import com.fairly.app.ui.components.ListRow
import com.fairly.app.ui.components.NavIcon
import com.fairly.app.ui.components.PasswordField
import com.fairly.app.ui.components.ScreenScaffold
import com.fairly.app.ui.components.SectionHeader
import com.fairly.app.ui.navigation.LocalMessenger
import com.fairly.app.ui.navigation.Routes
import com.fairly.app.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val auth: AuthRepository,
    private val lock: AppLockManager,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings(onboardingDone = true))
    val user = auth.currentUser
    val isDemoMode get() = auth.isDemoMode

    fun setTheme(m: ThemeMode) = viewModelScope.launch { repo.setTheme(m) }
    fun setCurrency(c: String) = viewModelScope.launch { repo.setCurrency(c) }
    fun setReminders(on: Boolean) = viewModelScope.launch { repo.setReminders(on) }

    fun setAppLock(on: Boolean) = viewModelScope.launch {
        // The user just proved who they are, so don't lock them out the moment it's enabled.
        if (on) lock.unlock()
        repo.setAppLock(on)
    }

    fun sendPasswordReset(onDone: (String) -> Unit) = viewModelScope.launch {
        val email = auth.currentUser.value?.email ?: return@launch
        val r = auth.sendPasswordReset(email)
        onDone(
            when {
                auth.isDemoMode -> "Password changes need cloud accounts (add Firebase)."
                r is AuthResult.Failure -> r.error.message
                else -> "Reset link sent to $email"
            }
        )
    }

    fun signOut() = viewModelScope.launch { auth.signOut() }

    fun deleteAccount(password: String, onResult: (String?) -> Unit) = viewModelScope.launch {
        when (val r = auth.deleteAccount(password.toCharArray())) {
            AuthResult.Success -> { repo.setAppLock(false); onResult(null) }
            is AuthResult.Failure -> onResult(r.error.message)
        }
    }
}

private val currencies = listOf("EUR" to "Euro (€)", "GBP" to "Pound sterling (£)", "USD" to "US dollar ($)")

@Composable
fun SettingsScreen(nav: NavController, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val messenger = LocalMessenger.current

    var dialog by remember { mutableStateOf<String?>(null) }
    var deletePassword by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(title = "Settings", large = true, navIcon = NavIcon.None) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {

            // Account card
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = MaterialTheme.shapes.large,
            ) {
                Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(Person(user?.id ?: "me", user?.displayName ?: "You"), 52.dp)
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(user?.displayName ?: "You", style = MaterialTheme.typography.titleMedium)
                        Text(user?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (vm.isDemoMode) {
                ListRow(
                    "Demo mode", subtitle = "Accounts are stored only on this phone",
                    icon = Icons.Outlined.PhoneAndroid,
                )
            }

            SectionHeader("Preferences", Modifier.padding(horizontal = Spacing.md))
            ListRow(
                "Currency", subtitle = currencies.firstOrNull { it.first == s.currency }?.second ?: s.currency,
                icon = Icons.Outlined.Euro, onClick = { dialog = "currency" },
            )
            ListRow("Appearance", subtitle = s.themeMode.label, icon = Icons.Outlined.DarkMode, onClick = { dialog = "theme" })
            ListRow(
                "Payment reminders", subtitle = "A gentle nudge when someone owes you",
                icon = Icons.Outlined.NotificationsNone,
                onClick = { vm.setReminders(!s.remindersEnabled) },
                trailing = { Switch(checked = s.remindersEnabled, onCheckedChange = null) },
            )

            SectionHeader("Security", Modifier.padding(horizontal = Spacing.md))
            ListRow(
                "App lock", subtitle = "Ask for fingerprint or screen lock when you open Fairly",
                icon = Icons.Outlined.Fingerprint,
                onClick = {
                    val enable = !s.appLockEnabled
                    when {
                        activity == null -> Unit
                        !BiometricAuth.isAvailable(activity) ->
                            messenger.show("Set up a fingerprint or screen lock on your phone first.")
                        // Confirm identity before changing a security setting either way.
                        else -> BiometricAuth.prompt(
                            activity,
                            title = if (enable) "Turn on app lock" else "Turn off app lock",
                            subtitle = "Confirm it's you",
                            onSuccess = {
                                vm.setAppLock(enable)
                                messenger.show(if (enable) "App lock is on" else "App lock is off")
                            },
                            onError = { messenger.show(it) },
                        )
                    }
                },
                trailing = { Switch(checked = s.appLockEnabled, onCheckedChange = null) },
            )
            ListRow(
                "Change password", subtitle = "We'll email you a secure link",
                icon = Icons.Outlined.Password,
                onClick = { vm.sendPasswordReset { messenger.show(it) } },
            )

            SectionHeader("Help", Modifier.padding(horizontal = Spacing.md))
            ListRow("Help & FAQ", icon = Icons.AutoMirrored.Outlined.HelpOutline, onClick = { nav.navigate(Routes.HELP) })
            ListRow("Privacy", subtitle = "What we store and why", icon = Icons.Outlined.PrivacyTip, onClick = { nav.navigate(Routes.PRIVACY) })
            ListRow(
                "Send feedback", icon = Icons.Outlined.MailOutline,
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                        .putExtra(Intent.EXTRA_SUBJECT, "Fairly feedback (v${BuildConfig.VERSION_NAME})")
                    runCatching { context.startActivity(intent) }
                        .onFailure { messenger.show("No email app found on this phone.") }
                },
            )
            ListRow("Version", subtitle = BuildConfig.VERSION_NAME, icon = Icons.Outlined.Info)

            HorizontalDivider(Modifier.padding(vertical = Spacing.md), color = MaterialTheme.colorScheme.outlineVariant)
            ListRow("Sign out", icon = Icons.AutoMirrored.Outlined.Logout, onClick = { dialog = "signout" })
            ListRow(
                "Delete account", subtitle = "Permanently remove your account",
                icon = Icons.Outlined.DeleteForever,
                onClick = { deletePassword = ""; deleteError = null; dialog = "delete" },
            )
            Spacer(Modifier.height(Spacing.xl))
        }
    }

    when (dialog) {
        "currency" -> ChoiceDialog(
            title = "Currency",
            options = currencies,
            selected = s.currency,
            onSelect = { vm.setCurrency(it); dialog = null },
            onDismiss = { dialog = null },
        )
        "theme" -> ChoiceDialog(
            title = "Appearance",
            options = ThemeMode.entries.map { it.name to it.label },
            selected = s.themeMode.name,
            onSelect = { vm.setTheme(ThemeMode.valueOf(it)); dialog = null },
            onDismiss = { dialog = null },
        )
        "signout" -> ConfirmDialog(
            title = "Sign out?",
            body = "You'll need your email and password to sign back in.",
            confirmLabel = "Sign out",
            destructive = false,
            onConfirm = { dialog = null; vm.signOut() },
            onDismiss = { dialog = null },
        )
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = null },
            icon = { androidx.compose.material3.Icon(Icons.Outlined.DeleteForever, null) },
            title = { Text("Delete your account?") },
            text = {
                Column {
                    Text("This can't be undone. Enter your password to confirm.")
                    Spacer(Modifier.height(Spacing.md))
                    PasswordField(value = deletePassword, onValueChange = { deletePassword = it; deleteError = null }, error = deleteError)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = deletePassword.isNotEmpty(),
                    onClick = {
                        vm.deleteAccount(deletePassword) { err ->
                            if (err == null) dialog = null else deleteError = err
                        }
                    },
                ) { Text("Delete forever", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Keep my account") } },
        )
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup()) {
                options.forEach { (key, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(Spacing.touch)
                            .selectable(selected = key == selected, role = Role.RadioButton, onClick = { onSelect(key) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = key == selected, onClick = null)
                        Spacer(Modifier.width(Spacing.md))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
