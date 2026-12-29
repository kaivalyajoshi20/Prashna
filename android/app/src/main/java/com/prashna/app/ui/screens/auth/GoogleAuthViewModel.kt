package com.prashna.app.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.common.UiState
import com.prashna.app.core.config.AppConfig
import com.prashna.app.domain.model.AuthSignInOutcome
import com.prashna.app.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GoogleAuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _authState = MutableStateFlow<UiState<AuthSignInOutcome>>(UiState.Idle)
    val authState: StateFlow<UiState<AuthSignInOutcome>> = _authState.asStateFlow()

    val isClientIdConfigured: Boolean
        get() = AppConfig.googleWebClientId.isNotBlank()

    fun onGoogleIdTokenReceived(idToken: String) {
        viewModelScope.launch {
            _authState.value = UiState.Loading
            when (val result = authRepository.signInWithGoogleIdToken(idToken)) {
                is AppResult.Success -> _authState.value = UiState.Success(result.data)
                is AppResult.Failure -> _authState.value = UiState.Error(result.error.userMessage)
            }
        }
    }

    fun switchGoogleAccount(onReady: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            _authState.value = UiState.Idle
            onReady()
        }
    }

    fun onCredentialFailure(message: String) {
        _authState.value = UiState.Error(message)
    }

    fun resetError() {
        _authState.value = UiState.Idle
    }
}
