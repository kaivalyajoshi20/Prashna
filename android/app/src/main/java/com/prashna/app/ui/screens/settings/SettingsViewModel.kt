package com.prashna.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.preferences.AppPreferences
import com.prashna.app.core.preferences.ThemeMode
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val appPreferences: AppPreferences,
    private val notificationRepository: NotificationRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = appPreferences.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    val notificationsOptIn: StateFlow<Boolean> = appPreferences.notificationsOptIn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val securityAlertsOptIn: StateFlow<Boolean> = appPreferences.securityAlertsOptIn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            appPreferences.setThemeMode(mode)
        }
    }

    fun setNotificationsOptIn(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.setNotificationsOptIn(enabled)
            if (enabled) {
                notificationRepository.subscribeCampusTopic("campus_general")
            } else {
                notificationRepository.unsubscribeCampusTopic("campus_general")
            }
        }
    }

    fun setSecurityAlertsOptIn(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.setSecurityAlertsOptIn(enabled)
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            appPreferences.clearSessionScopedPreferences()
            authRepository.signOut()
            onSignedOut()
        }
    }
}
