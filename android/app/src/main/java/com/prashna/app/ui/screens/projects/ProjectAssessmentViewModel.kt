package com.prashna.app.ui.screens.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.validation.ProjectValidators
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.AggregatedAssessmentResult
import com.prashna.app.domain.model.AssessmentCriterion
import com.prashna.app.domain.model.ConfidentialEvaluationView
import com.prashna.app.domain.model.EvidenceFileItem
import com.prashna.app.domain.model.PeerAssessmentAssignment
import com.prashna.app.domain.model.ProjectActivityLog
import com.prashna.app.domain.model.ProjectMember
import com.prashna.app.domain.model.ProjectMilestone
import com.prashna.app.domain.model.ProjectRecord
import com.prashna.app.domain.model.ProjectSubmission
import com.prashna.app.domain.model.SubmissionStatus
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.PeerEvaluationRepository
import com.prashna.app.domain.repository.ProjectEvidenceSubmissionRepository
import com.prashna.app.domain.repository.ProjectManagementRepository
import com.prashna.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProjectAssessmentUiState(
    val profile: UserProfile? = null,
    val myProjects: List<ProjectRecord> = emptyList(),
    val facultyProjects: List<ProjectRecord> = emptyList(),
    val selectedProjectId: String = "",
    val selectedSubmissionId: String = "",
    val members: List<ProjectMember> = emptyList(),
    val milestones: List<ProjectMilestone> = emptyList(),
    val submissions: List<ProjectSubmission> = emptyList(),
    val activityLogs: List<ProjectActivityLog> = emptyList(),
    val peerAssignments: List<PeerAssessmentAssignment> = emptyList(),
    val aggregatedResults: List<AggregatedAssessmentResult> = emptyList(),
    val facultyEvaluations: List<ConfidentialEvaluationView> = emptyList(),
    val stagedEvidence: List<EvidenceFileItem> = emptyList(),
    val criteria: List<AssessmentCriterion> = defaultCriteria(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
) {
    val isAuthorizedFaculty: Boolean
        get() = profile?.accountType == AccountType.FACULTY && profile.facultyApproved

    val activeProject: ProjectRecord?
        get() = (myProjects + facultyProjects).firstOrNull { it.projectId == selectedProjectId }
            ?: myProjects.firstOrNull()
            ?: facultyProjects.firstOrNull()

    val activeSubmission: ProjectSubmission?
        get() = submissions.firstOrNull { it.submissionId == selectedSubmissionId }
            ?: submissions.firstOrNull()
}

private fun defaultCriteria(): List<AssessmentCriterion> = listOf(
    AssessmentCriterion("originality", "Originality & Novelty", 15, 5),
    AssessmentCriterion("technical", "Technical Execution", 20, 5),
    AssessmentCriterion("problemSolving", "Problem Solving", 15, 5),
    AssessmentCriterion("creativity", "Creativity & Design", 10, 5),
    AssessmentCriterion("usefulness", "Practical Usefulness", 15, 5),
    AssessmentCriterion("documentation", "Documentation Quality", 10, 5),
    AssessmentCriterion("presentation", "Presentation Clarity", 10, 5),
    AssessmentCriterion("contribution", "Team Contribution", 5, 5),
)

@HiltViewModel
class ProjectAssessmentViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val projectRepository: ProjectManagementRepository,
    private val evidenceRepository: ProjectEvidenceSubmissionRepository,
    private val peerRepository: PeerEvaluationRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProjectAssessmentUiState())
    val uiState: StateFlow<ProjectAssessmentUiState> = _uiState.asStateFlow()

    private var projectObservers: MutableList<Job> = mutableListOf()

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val uid = authRepository.currentUserId.firstOrNull()
            val profile = if (uid != null) {
                runCatching { userRepository.observeUserProfile(uid).firstOrNull() }.getOrNull()
            } else {
                null
            }
            _uiState.update { it.copy(profile = profile, isLoading = false) }
            if (uid == null || profile == null || profile.collegeId.isBlank()) return@launch

            val collegeId = profile.collegeId
            launch {
                projectRepository.observeMyProjects(collegeId, uid).collect { list ->
                    _uiState.update { state ->
                        val nextId = state.selectedProjectId.ifBlank { list.firstOrNull()?.projectId.orEmpty() }
                        state.copy(myProjects = list, selectedProjectId = nextId)
                    }
                    val chosen = _uiState.value.selectedProjectId
                    if (chosen.isNotBlank() && projectObservers.isEmpty()) {
                        observeProjectDetails(collegeId, chosen)
                    }
                }
            }
            if (profile.accountType == AccountType.FACULTY && profile.facultyApproved) {
                launch {
                    projectRepository.observeFacultyAssignedProjects(collegeId, uid).collect { list ->
                        _uiState.update { it.copy(facultyProjects = list) }
                    }
                }
            }
            launch {
                peerRepository.observeMyAssignments(collegeId, uid).collect { list ->
                    _uiState.update { it.copy(peerAssignments = list) }
                }
            }
        }
    }

    fun selectProject(projectId: String) {
        val collegeId = _uiState.value.profile?.collegeId.orEmpty()
        _uiState.update { it.copy(selectedProjectId = projectId, selectedSubmissionId = "", errorMessage = null, statusMessage = null) }
        if (collegeId.isNotBlank() && projectId.isNotBlank()) {
            observeProjectDetails(collegeId, projectId)
        }
    }

    fun selectSubmission(submissionId: String) {
        _uiState.update { it.copy(selectedSubmissionId = submissionId, errorMessage = null) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun observeProjectDetails(collegeId: String, projectId: String) {
        projectObservers.forEach { it.cancel() }
        projectObservers.clear()
        projectObservers += viewModelScope.launch {
            projectRepository.observeProjectMembers(collegeId, projectId).collect { items ->
                _uiState.update { it.copy(members = items) }
            }
        }
        projectObservers += viewModelScope.launch {
            projectRepository.observeProjectMilestones(collegeId, projectId).collect { items ->
                _uiState.update { it.copy(milestones = items) }
            }
        }
        projectObservers += viewModelScope.launch {
            evidenceRepository.observeSubmissions(collegeId, projectId).collect { items ->
                _uiState.update { state ->
                    val nextSub = state.selectedSubmissionId.ifBlank { items.firstOrNull()?.submissionId.orEmpty() }
                    state.copy(submissions = items, selectedSubmissionId = nextSub)
                }
            }
        }
        projectObservers += viewModelScope.launch {
            projectRepository.observeProjectActivity(collegeId, projectId).collect { items ->
                _uiState.update { it.copy(activityLogs = items) }
            }
        }
        projectObservers += viewModelScope.launch {
            peerRepository.observeAggregatedResults(collegeId, projectId).collect { items ->
                _uiState.update { it.copy(aggregatedResults = items) }
            }
        }
    }

    fun createProject(
        title: String,
        description: String,
        subject: String,
        semester: String,
        objectivesText: String,
        isGroupProject: Boolean,
        deadlineEpochMs: Long,
        onCreated: (String) -> Unit,
    ) {
        val profile = _uiState.value.profile
        val deptId = profile?.departmentId.orEmpty().ifBlank { "cse" }
        val error = ProjectValidators.validateProject(title, description, subject, deptId)
        if (error != null) {
            _uiState.update { it.copy(errorMessage = error) }
            return
        }
        val collegeId = profile?.collegeId.orEmpty()
        if (collegeId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Complete college verification before creating a project.") }
            return
        }
        val objectives = objectivesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (
                val res = projectRepository.createProject(
                    collegeId = collegeId,
                    title = title.trim(),
                    description = description.trim(),
                    subject = subject.trim(),
                    departmentId = deptId,
                    semester = semester.trim().ifBlank { "Semester 6" },
                    objectives = objectives,
                    isGroupProject = isGroupProject,
                    deadlineEpochMs = deadlineEpochMs,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            selectedProjectId = res.data,
                            statusMessage = "Project created in your verified college workspace.",
                        )
                    }
                    observeProjectDetails(collegeId, res.data)
                    onCreated(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun addTeamMember(projectId: String, memberUid: String, role: String) {
        if (memberUid.trim().length < 4 || role.trim().length < 2) {
            _uiState.update { it.copy(errorMessage = "Enter a valid college member ID and role.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = projectRepository.addTeamMember(projectId, memberUid.trim(), role.trim())) {
                is AppResult.Success -> _uiState.update { it.copy(isSubmitting = false, statusMessage = "Team member added.") }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun saveMilestone(projectId: String, milestoneId: String, title: String, dueEpochMs: Long, completed: Boolean) {
        if (title.trim().length < 4) {
            _uiState.update { it.copy(errorMessage = "Milestone title must be at least 4 characters.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = projectRepository.upsertMilestone(projectId, milestoneId, title.trim(), dueEpochMs, completed)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, statusMessage = "Milestone updated. Progress is now ${res.data}%.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun stageEvidenceSample(fileName: String, mimeType: String, sizeBytes: Long) {
        val err = ProjectValidators.validateEvidenceFile(fileName, mimeType, sizeBytes, _uiState.value.stagedEvidence.size)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }
        val projectId = _uiState.value.selectedProjectId.ifBlank { "draft" }
        val collegeId = _uiState.value.profile?.collegeId.orEmpty().ifBlank { "campus" }
        val nextVer = (_uiState.value.submissions.maxOfOrNull { it.version } ?: 0) + 1
        val item = EvidenceFileItem(
            evidenceId = "ev_${System.currentTimeMillis()}",
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            storagePath = "evidence/$collegeId/$projectId/v$nextVer/$fileName",
            sha256Checksum = "pending_upload_sha256",
            version = nextVer,
        )
        _uiState.update { it.copy(stagedEvidence = it.stagedEvidence + item, errorMessage = null) }
    }

    fun removeStagedEvidence(evidenceId: String) {
        _uiState.update { it.copy(stagedEvidence = it.stagedEvidence.filterNot { f -> f.evidenceId == evidenceId }) }
    }

    fun submitEvidence(
        projectId: String,
        milestoneId: String,
        title: String,
        description: String,
        repoUrl: String,
        videoUrl: String,
        demoUrl: String,
        isResubmission: Boolean,
        onSubmitted: (Int) -> Unit,
    ) {
        if (title.trim().length < 5) {
            _uiState.update { it.copy(errorMessage = "Enter a submission title (at least 5 characters).") }
            return
        }
        val urlError = ProjectValidators.validateHttpsUrl(repoUrl, "Repository URL")
            ?: ProjectValidators.validateHttpsUrl(videoUrl, "Video URL")
            ?: ProjectValidators.validateHttpsUrl(demoUrl, "Demo URL")
        if (urlError != null) {
            _uiState.update { it.copy(errorMessage = urlError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (
                val res = evidenceRepository.submitEvidenceVersion(
                    projectId = projectId,
                    milestoneId = milestoneId,
                    title = title.trim(),
                    description = description.trim(),
                    repoUrl = repoUrl.trim(),
                    videoUrl = videoUrl.trim(),
                    demoUrl = demoUrl.trim(),
                    evidenceItems = _uiState.value.stagedEvidence,
                    isResubmission = isResubmission,
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            stagedEvidence = emptyList(),
                            statusMessage = "Evidence version v${res.data} submitted for faculty review.",
                        )
                    }
                    onSubmitted(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun submitFacultyDecision(
        submissionId: String,
        decision: SubmissionStatus,
        feedback: String,
        evidenceInsufficient: Boolean,
        onDone: () -> Unit,
    ) {
        val err = ProjectValidators.validateFacultyDecision(decision.name, feedback)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (val res = evidenceRepository.reviewSubmission(submissionId, decision, feedback.trim(), evidenceInsufficient)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            statusMessage = "Official decision recorded: ${decision.displayLabel} (Audit ID: ${res.data.take(8)}).",
                        )
                    }
                    onDone()
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun submitPeerEvaluation(
        campaignId: String,
        projectId: String,
        submissionId: String,
        criterionScores: Map<String, Int>,
        writtenFeedback: String,
        improvementSuggestion: String,
        onSubmitted: () -> Unit,
    ) {
        val err = ProjectValidators.validatePeerEvaluation(criterionScores, writtenFeedback)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null, statusMessage = null) }
            when (
                val res = peerRepository.submitConfidentialEvaluation(
                    campaignId = campaignId,
                    projectId = projectId,
                    submissionId = submissionId,
                    criterionScores = criterionScores,
                    writtenFeedback = writtenFeedback.trim(),
                    improvementSuggestion = improvementSuggestion.trim(),
                )
            ) {
                is AppResult.Success -> {
                    val thresholdMsg = if (res.data) {
                        "Confidential evaluation saved. Minimum threshold met for aggregated feedback."
                    } else {
                        "Confidential evaluation saved. Results stay hidden until enough peer reviews arrive."
                    }
                    _uiState.update { it.copy(isSubmitting = false, statusMessage = thresholdMsg) }
                    onSubmitted()
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun loadFacultyEvaluations(campaignId: String, projectId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = peerRepository.fetchIndividualEvaluationsForFaculty(campaignId, projectId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        facultyEvaluations = res.data,
                        statusMessage = "Loaded ${res.data.size} de-identified evaluations. Access recorded in audit log.",
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }
}
