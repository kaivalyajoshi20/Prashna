package com.prashna.app.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.preferences.AppPreferences
import com.prashna.app.core.security.AuthSessionState
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val appPreferences: AppPreferences,
) : ViewModel() {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Initializing)
    val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    init {
        resolveInitialDestination()
    }

    fun resolveInitialDestination() {
        viewModelScope.launch {
            val onboardingDone = appPreferences.onboardingCompleted.first()
            val uid = authRepository.currentUserId.first()
            val profile = if (uid != null) {
                runCatching { userRepository.observeUserProfile(uid).first() }.getOrNull()
            } else {
                null
            }
            _sessionState.value = AuthSessionState.resolve(
                isSignedIn = uid != null,
                onboardingCompleted = onboardingDone,
                profile = profile,
            )
        }
    }
}
