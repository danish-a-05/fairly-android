package com.fairly.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fairly.app.data.settings.ThemeMode
import com.fairly.app.ui.RootState
import com.fairly.app.ui.RootViewModel
import com.fairly.app.ui.auth.AuthFlow
import com.fairly.app.ui.auth.VerifyEmailScreen
import com.fairly.app.ui.lock.LockScreen
import com.fairly.app.ui.navigation.MainApp
import com.fairly.app.ui.onboarding.OnboardingScreen
import com.fairly.app.ui.theme.FairlyTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single activity. Extends FragmentActivity (not plain ComponentActivity) because
 * androidx.biometric's BiometricPrompt needs a FragmentActivity host.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val root: RootViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by root.themeMode.collectAsStateWithLifecycle()
            val state by root.state.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            // Keep status-bar icons readable when the in-app theme differs from the system.
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            FairlyTheme(themeMode) {
                Root(state)
            }
        }
    }

    @Composable
    private fun Root(state: RootState) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                contentKey = { it::class },
                label = "root",
            ) { s ->
                when (s) {
                    RootState.Loading -> Box(Modifier.fillMaxSize())
                    RootState.Onboarding -> OnboardingScreen(onFinish = { root.finishOnboarding() })
                    RootState.SignedOut -> AuthFlow(onSignedIn = { root.onSignedIn() })
                    RootState.NeedsVerification -> VerifyEmailScreen()
                    RootState.Locked -> LockScreen()
                    RootState.Ready -> MainApp()
                }
            }
        }
    }
}
