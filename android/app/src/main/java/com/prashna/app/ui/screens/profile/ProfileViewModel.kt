package com.prashna.app.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.validation.Validators
import com.prashna.app.domain.model.UserPrivatePii
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: UserProfile? = null,
    val privatePii: UserPrivatePii? = null,
    val displayNameInput: String = "",
    val bioInput: String = "",
    val nameError: String? = null,
    val bioError: String? = null,
    val isSaving: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val uid = authRepository.currentUserId.firstOrNull() ?: return@launch
            val profile = runCatching { userRepository.observeUserProfile(uid).firstOrNull() }.getOrNull()
            val pii = runCatching { userRepository.observePrivatePii(uid).firstOrNull() }.getOrNull()
            _uiState.update {
                it.copy(
                    profile = profile,
                    privatePii = pii,
                    displayNameInput = profile?.displayName.orEmpty(),
                    bioInput = profile?.bio.orEmpty(),
                )
            }
        }
    }

    fun onNameChanged(value: String) {
        _uiState.update { it.copy(displayNameInput = value, nameError = null, feedbackMessage = null) }
    }

    fun onBioChanged(value: String) {
        _uiState.update { it.copy(bioInput = value, bioError = null, feedbackMessage = null) }
    }

    fun saveProfile(markCompleted: Boolean = false, onSuccess: (() -> Unit)? = null) {
        val current = _uiState.value
        val uid = current.profile?.uid ?: return
        val nameCheck = Validators.validateDisplayName(current.displayNameInput)
        val bioCheck = Validators.validateBio(current.bioInput)
        if (!nameCheck.isValid || !bioCheck.isValid) {
            _uiState.update {
                it.copy(nameError = nameCheck.errorOrNull, bioError = bioCheck.errorOrNull)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, feedbackMessage = null) }
            when (
                val result = userRepository.updateProfileBasics(
                    uid = uid,
                    displayName = current.displayNameInput,
                    bio = current.bioInput,
                    markProfileCompleted = markCompleted,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            feedbackMessage = "Profile updated.",
                            profile = it.profile?.copy(
                                displayName = current.displayNameInput.trim(),
                                bio = current.bioInput.trim(),
                                profileCompleted = markCompleted || it.profile.profileCompleted,
                            ),
                        )
                    }
                    onSuccess?.invoke()
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = result.error.userMessage)
                }
            }
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut()
            onSignedOut()
        }
    }
}
