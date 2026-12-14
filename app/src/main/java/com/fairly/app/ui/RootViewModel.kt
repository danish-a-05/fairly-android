package com.fairly.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fairly.app.core.security.AppLockManager
import com.fairly.app.data.auth.AuthRepository
import com.fairly.app.data.settings.AppSettings
import com.fairly.app.data.settings.SettingsRepository
import com.fairly.app.data.settings.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Which top-level experience to show. Order matters: each gate must be passed in turn. */
sealed interface RootState {
    data object Loading : RootState
    data object Onboarding : RootState
    data object SignedOut : RootState
    data object NeedsVerification : RootState
    data object Locked : RootState
    data object Ready : RootState
}

@HiltViewModel
class RootViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val settingsRepo: SettingsRepository,
    private val lock: AppLockManager,
) : ViewModel() {

    private val settings: StateFlow<AppSettings?> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val themeMode: StateFlow<ThemeMode> = settings
        .map { it?.themeMode ?: ThemeMode.System }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.System)

    val state: StateFlow<RootState> = combine(settings, auth.currentUser, lock.locked) { s, user, locked ->
        when {
            s == null -> RootState.Loading
            !s.onboardingDone -> RootState.Onboarding
            user == null -> RootState.SignedOut
            !user.emailVerified -> RootState.NeedsVerification
            s.appLockEnabled && locked -> RootState.Locked
            else -> RootState.Ready
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootState.Loading)

    fun finishOnboarding() = viewModelScope.launch { settingsRepo.setOnboardingDone() }

    /** Called right after a successful password sign-in: no need to unlock twice. */
    fun onSignedIn() = lock.unlock()
}
