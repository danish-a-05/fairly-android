package com.fairly.app.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.fairly.app.ui.components.FairlyTextField
import com.fairly.app.ui.components.Notice
import com.fairly.app.ui.components.PasswordField
import com.fairly.app.ui.components.PasswordStrength
import com.fairly.app.ui.components.PrimaryButton
import com.fairly.app.ui.components.SecureScreen
import com.fairly.app.ui.theme.Spacing

/** Sign in ↔ sign up ↔ forgot password. Shares one ViewModel so a typed email carries over. */
@Composable
fun AuthFlow(onSignedIn: () -> Unit) {
    val nav = rememberNavController()
    val vm: AuthViewModel = hiltViewModel()
    SecureScreen()
    NavHost(navController = nav, startDestination = "signin") {
        composable("signin") {
            SignInScreen(
                vm = vm,
                onSignedIn = onSignedIn,
                onCreateAccount = { vm.reset(); nav.navigate("signup") },
                onForgot = { nav.navigate("forgot") },
            )
        }
        composable("signup") {
            SignUpScreen(vm = vm, onBack = { vm.reset(); nav.popBackStack() }, onSignedUp = onSignedIn)
        }
        composable("forgot") {
            ForgotPasswordScreen(vm = vm, onBack = { nav.popBackStack() })
        }
    }
}

@Composable
private fun AuthScaffold(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 480.dp) // stays readable on tablets and foldables
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg),
        ) {
            Box(Modifier.height(Spacing.touch).fillMaxWidth()) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            }
            Spacer(Modifier.height(Spacing.lg))
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(Spacing.sm))
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.xl))
            content()
            Spacer(Modifier.height(Spacing.xl))
        }
    }
}

@Composable
private fun ErrorBanner(error: String?) {
    AnimatedVisibility(visible = error != null) {
        Column {
            Notice(
                text = error.orEmpty(),
                icon = Icons.Outlined.ErrorOutline,
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(Spacing.md))
        }
    }
}

@Composable
private fun DemoModeNotice() {
    Notice(
        text = "Demo mode: accounts are stored securely on this phone only. Add Firebase to enable cloud accounts.",
        icon = Icons.Outlined.PhoneAndroid,
    )
    Spacer(Modifier.height(Spacing.lg))
}

@Composable
fun SignInScreen(vm: AuthViewModel, onSignedIn: () -> Unit, onCreateAccount: () -> Unit, onForgot: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current

    AuthScaffold(
        title = "Welcome back",
        subtitle = "Sign in to see who owes what.",
    ) {
        if (vm.isDemoMode) DemoModeNotice()
        ErrorBanner(s.error)

        FairlyTextField(
            value = s.email, onValueChange = vm::onEmail, label = "Email",
            error = s.emailError, keyboardType = KeyboardType.Email,
            onImeAction = { focus.moveFocus(FocusDirection.Down) },
        )
        Spacer(Modifier.height(Spacing.sm))
        PasswordField(
            value = s.password, onValueChange = vm::onPassword,
            error = if (s.showErrors && s.password.isEmpty()) "Enter your password" else null,
            onImeAction = { focus.clearFocus(); vm.signIn(onSignedIn) },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onForgot) { Text("Forgot password?") }
        }
        Spacer(Modifier.height(Spacing.md))
        PrimaryButton("Sign in", onClick = { focus.clearFocus(); vm.signIn(onSignedIn) }, loading = s.loading)
        Spacer(Modifier.height(Spacing.lg))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("New to Fairly?", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onCreateAccount) { Text("Create an account") }
        }
    }
}

@Composable
fun SignUpScreen(vm: AuthViewModel, onBack: () -> Unit, onSignedUp: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current

    AuthScaffold(
        title = "Create your account",
        subtitle = "Takes about 30 seconds. You can change any of this later.",
        onBack = onBack,
    ) {
        if (vm.isDemoMode) DemoModeNotice()
        ErrorBanner(s.error)

        FairlyTextField(
            value = s.name, onValueChange = vm::onName, label = "Your name",
            error = s.nameError, supporting = "Shown to people in your groups",
            onImeAction = { focus.moveFocus(FocusDirection.Down) },
        )
        Spacer(Modifier.height(Spacing.sm))
        FairlyTextField(
            value = s.email, onValueChange = vm::onEmail, label = "Email",
            error = s.emailError, keyboardType = KeyboardType.Email,
            onImeAction = { focus.moveFocus(FocusDirection.Down) },
        )
        Spacer(Modifier.height(Spacing.sm))
        PasswordField(
            value = s.password, onValueChange = vm::onPassword,
            imeAction = ImeAction.Next, onImeAction = { focus.moveFocus(FocusDirection.Down) },
        )
        PasswordStrength(s.policy, Modifier.padding(horizontal = Spacing.xs))
        Spacer(Modifier.height(Spacing.md))
        PasswordField(
            value = s.confirm, onValueChange = vm::onConfirm, label = "Confirm password",
            error = s.confirmError ?: if (s.showErrors && s.confirm.isEmpty()) "Type your password again" else null,
            onImeAction = { focus.clearFocus() },
        )
        Spacer(Modifier.height(Spacing.sm))
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = s.acceptedTerms, role = Role.Checkbox, onValueChange = vm::onTerms)
                .padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = s.acceptedTerms, onCheckedChange = null)
            Spacer(Modifier.size(Spacing.sm))
            Text(
                "I agree to the Terms and Privacy Policy",
                style = MaterialTheme.typography.bodyMedium,
                color = if (s.showErrors && !s.acceptedTerms) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(Spacing.lg))
        PrimaryButton(
            "Create account",
            onClick = { focus.clearFocus(); vm.signUp(onSignedUp) },
            loading = s.loading,
        )
        Spacer(Modifier.height(Spacing.md))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Outlined.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(Spacing.xs))
            Text(
                "Your password is never stored in plain text.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ForgotPasswordScreen(vm: AuthViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()

    AuthScaffold(
        title = if (s.resetSent) "Check your inbox" else "Reset your password",
        subtitle = if (s.resetSent)
            "If ${s.email} has a Fairly account, a reset link is on its way. It can take a minute — check spam too."
        else "Enter the email you signed up with and we'll send you a link to choose a new password.",
        onBack = onBack,
    ) {
        if (s.resetSent) {
            Icon(
                Icons.Outlined.MarkEmailRead, null,
                Modifier.size(64.dp).align(Alignment.CenterHorizontally),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(Spacing.xl))
            PrimaryButton("Back to sign in", onClick = onBack)
        } else {
            ErrorBanner(s.error)
            FairlyTextField(
                value = s.email, onValueChange = vm::onEmail, label = "Email",
                error = s.emailError, keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Send, onImeAction = vm::sendReset,
            )
            Spacer(Modifier.height(Spacing.lg))
            PrimaryButton("Send reset link", onClick = vm::sendReset, loading = s.loading)
        }
    }
}
