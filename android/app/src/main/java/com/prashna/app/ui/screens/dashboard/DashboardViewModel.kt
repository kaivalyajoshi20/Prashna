package com.prashna.app.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.DashboardModuleSlot
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val profile: UserProfile? = null,
    val modules: List<DashboardModuleSlot> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        loadDashboard()
    }

    private fun loadDashboard() {
        viewModelScope.launch {
            val uid = authRepository.currentUserId.firstOrNull()
            val profile = if (uid != null) {
                runCatching { userRepository.observeUserProfile(uid).firstOrNull() }.getOrNull()
            } else {
                null
            }
            val isFaculty = profile?.accountType == AccountType.FACULTY && profile.facultyApproved
            _uiState.value = DashboardUiState(
                profile = profile,
                modules = buildModuleSlots(isFaculty),
                isLoading = false,
            )
        }
    }

    private fun buildModuleSlots(isFaculty: Boolean): List<DashboardModuleSlot> = listOf(
        DashboardModuleSlot(
            id = "qa",
            title = if (isFaculty) "Classroom Q&A Moderation" else "Anonymous Classroom Q&A",
            subtitle = if (isFaculty) {
                "Moderated community feed with audited author disclosure."
            } else {
                "Ask doubts, answer peers, and discuss anonymously inside your college."
            },
            partLabel = "Live · Part 3",
            facultyOnly = false,
            enabled = true,
        ),
        DashboardModuleSlot(
            id = "evidence",
            title = if (isFaculty) "Faculty Approval Queue" else "Project Evidence Reviews",
            subtitle = if (isFaculty) {
                "Inspect versioned evidence and issue official approval or rejection decisions."
            } else {
                "Create projects, track milestones, and submit versioned evidence for approval."
            },
            partLabel = "Live · Part 4",
            facultyOnly = false,
            enabled = true,
        ),
        DashboardModuleSlot(
            id = "peer",
            title = "Confidential Peer Assessments",
            subtitle = "Private rubric evaluations with k-anonymous aggregated feedback.",
            partLabel = "Live · Part 4",
            facultyOnly = false,
            enabled = true,
        ),
        DashboardModuleSlot(
            id = "governance",
            title = "Admin, Moderation & Security Hub",
            subtitle = "Global search, unified notifications, platform settings, read-only restrictions, and immutable audit logs.",
            partLabel = "Live · Part 5",
            facultyOnly = false,
            enabled = true,
        ),
    )
}
