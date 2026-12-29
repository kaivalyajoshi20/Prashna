package com.prashna.app.ui.screens.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.common.AppResult
import com.prashna.app.domain.model.AccountStatus
import com.prashna.app.domain.model.GlobalSearchResultItem
import com.prashna.app.domain.model.ModerationActionRecord
import com.prashna.app.domain.model.ModerationDecision
import com.prashna.app.domain.model.PlatformSettingsRecord
import com.prashna.app.domain.model.SecurityAuditLogRecord
import com.prashna.app.domain.model.UnifiedNotificationCategory
import com.prashna.app.domain.repository.GlobalSearchRepository
import com.prashna.app.domain.repository.PlatformAdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AdminPlatformUiState(
    val isSuperAdmin: Boolean = false,
    val isCheckingRole: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val moderationHistory: List<ModerationActionRecord> = emptyList(),
    val securityLogs: List<SecurityAuditLogRecord> = emptyList(),
    val platformSettings: PlatformSettingsRecord = PlatformSettingsRecord(),
    val searchQuery: String = "",
    val searchScope: String = "ALL",
    val searchResults: List<GlobalSearchResultItem> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val isSearching: Boolean = false,
    val selectedNotificationCategory: UnifiedNotificationCategory = UnifiedNotificationCategory.ALL,
)

@HiltViewModel
class AdminAndPlatformViewModel @Inject constructor(
    private val adminRepository: PlatformAdminRepository,
    private val searchRepository: GlobalSearchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminPlatformUiState())
    val uiState: StateFlow<AdminPlatformUiState> = _uiState.asStateFlow()

    init {
        checkAccessAndObserve()
    }

    private fun checkAccessAndObserve() {
        viewModelScope.launch {
            val isAdmin = adminRepository.isCurrentUserSuperAdmin()
            _uiState.update { it.copy(isSuperAdmin = isAdmin, isCheckingRole = false) }
            if (isAdmin) {
                launch {
                    adminRepository.observeModerationHistory().collect { history ->
                        _uiState.update { it.copy(moderationHistory = history) }
                    }
                }
                launch {
                    adminRepository.observeSecurityAuditLogs().collect { logs ->
                        _uiState.update { it.copy(securityLogs = logs) }
                    }
                }
            }
            launch {
                adminRepository.observePlatformSettings().collect { settings ->
                    _uiState.update { it.copy(platformSettings = settings) }
                }
            }
        }
    }

    fun clearBanners() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    fun upsertCollege(collegeId: String, code: String, name: String, city: String, active: Boolean = true) {
        if (collegeId.isBlank() || code.isBlank() || name.length < 3) {
            _uiState.update { it.copy(errorMessage = "Provide college ID, code, and full name.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = adminRepository.upsertCollege(collegeId, code, name, city, active)) {
                is AppResult.Success -> _uiState.update { it.copy(isSubmitting = false, statusMessage = "Saved college ${res.data}.") }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun upsertDomain(domain: String, collegeId: String, institutionName: String, active: Boolean = true) {
        if (!domain.contains(".") || collegeId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Provide a valid institutional domain and college ID.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = adminRepository.upsertApprovedDomain(domain, collegeId, institutionName, active)) {
                is AppResult.Success -> _uiState.update { it.copy(isSubmitting = false, statusMessage = "Approved domain updated: ${res.data}") }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun reviewFaculty(approvalId: String, approved: Boolean, notes: String) {
        if (approvalId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter a valid faculty approval request ID.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = adminRepository.reviewFacultyRequest(approvalId, approved, notes)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, statusMessage = if (approved) "Faculty account approved." else "Faculty request rejected.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun setUserAccountStatus(targetUid: String, status: AccountStatus, reason: String) {
        if (targetUid.isBlank() || reason.trim().length < 10) {
            _uiState.update { it.copy(errorMessage = "Enter user UID and at least 10 characters of audit reason.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = adminRepository.setUserAccountStatus(targetUid.trim(), status, reason.trim())) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, statusMessage = "Account set to ${status.displayLabel} (logged).")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun moderateReport(reportId: String, decision: ModerationDecision, reason: String) {
        if (reportId.isBlank() || reason.trim().length < 10) {
            _uiState.update { it.copy(errorMessage = "Provide report ID and at least 10 characters of justification.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = adminRepository.moderateReport(reportId.trim(), decision, reason.trim())) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, statusMessage = "Moderation recorded (${res.data.take(8)}).")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun savePlatformSettings(settings: PlatformSettingsRecord) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = adminRepository.updatePlatformSettings(settings)) {
                is AppResult.Success -> _uiState.update { it.copy(isSubmitting = false, statusMessage = "Platform settings saved and audited.") }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun runGlobalSearch(query: String, scope: String = _uiState.value.searchScope) {
        val trimmed = query.trim()
        _uiState.update { state ->
            val updatedRecent = if (trimmed.length >= 2) {
                (listOf(trimmed) + state.recentSearches.filterNot { r -> r.equals(trimmed, ignoreCase = true) }).take(6)
            } else {
                state.recentSearches
            }
            state.copy(searchQuery = query, searchScope = scope, isSearching = true, recentSearches = updatedRecent, errorMessage = null)
        }
        viewModelScope.launch {
            when (val res = searchRepository.searchCampus(trimmed, scope)) {
                is AppResult.Success -> _uiState.update { it.copy(isSearching = false, searchResults = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(isSearching = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun selectNotificationCategory(category: UnifiedNotificationCategory) {
        _uiState.update { it.copy(selectedNotificationCategory = category) }
    }
}
