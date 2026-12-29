package com.prashna.app.ui.screens.verification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.validation.Validators
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.repository.VerificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EmailVerificationUiState(
    val email: String = "",
    val emailError: String? = null,
    val code: String = "",
    val codeError: String? = null,
    val codeSent: Boolean = false,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val verifiedProfile: UserProfile? = null,
)

@HiltViewModel
class EmailVerificationViewModel @Inject constructor(
    private val verificationRepository: VerificationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EmailVerificationUiState())
    val uiState: StateFlow<EmailVerificationUiState> = _uiState.asStateFlow()

    fun onEmailChanged(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, errorMessage = null) }
    }

    fun onCodeChanged(value: String) {
        _uiState.update { it.copy(code = value.filter(Char::isDigit).take(6), codeError = null, errorMessage = null) }
    }

    fun sendVerificationCode() {
        val current = _uiState.value
        val validation = Validators.validateCollegeEmail(current.email)
        if (!validation.isValid) {
            _uiState.update { it.copy(emailError = validation.errorOrNull) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            when (val result = verificationRepository.requestCollegeEmailVerification(current.email)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        codeSent = true,
                        statusMessage = result.data,
                    )
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.userMessage)
                }
            }
        }
    }

    fun confirmCode() {
        val current = _uiState.value
        val emailCheck = Validators.validateCollegeEmail(current.email)
        val codeCheck = Validators.validateVerificationCode(current.code)
        if (!emailCheck.isValid || !codeCheck.isValid) {
            _uiState.update {
                it.copy(emailError = emailCheck.errorOrNull, codeError = codeCheck.errorOrNull)
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = verificationRepository.confirmCollegeEmailCode(current.email, current.code)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isLoading = false, verifiedProfile = result.data)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.error.userMessage)
                }
            }
        }
    }
}
