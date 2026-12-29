package com.prashna.app.domain.repository

import com.prashna.app.core.common.AppResult
import com.prashna.app.domain.model.AggregatedAssessmentResult
import com.prashna.app.domain.model.ConfidentialEvaluationView
import com.prashna.app.domain.model.EvidenceFileItem
import com.prashna.app.domain.model.PeerAssessmentAssignment
import com.prashna.app.domain.model.ProjectActivityLog
import com.prashna.app.domain.model.ProjectMember
import com.prashna.app.domain.model.ProjectMilestone
import com.prashna.app.domain.model.ProjectRecord
import com.prashna.app.domain.model.ProjectSubmission
import com.prashna.app.domain.model.SubmissionStatus
import kotlinx.coroutines.flow.Flow

interface ProjectManagementRepository {
    fun observeMyProjects(collegeId: String, uid: String): Flow<List<ProjectRecord>>
    fun observeFacultyAssignedProjects(collegeId: String, facultyUid: String): Flow<List<ProjectRecord>>
    fun observeProjectMembers(collegeId: String, projectId: String): Flow<List<ProjectMember>>
    fun observeProjectMilestones(collegeId: String, projectId: String): Flow<List<ProjectMilestone>>
    fun observeProjectActivity(collegeId: String, projectId: String): Flow<List<ProjectActivityLog>>
    suspend fun createProject(
        collegeId: String,
        title: String,
        description: String,
        subject: String,
        departmentId: String,
        semester: String,
        objectives: List<String>,
        isGroupProject: Boolean,
        deadlineEpochMs: Long,
    ): AppResult<String>
    suspend fun addTeamMember(projectId: String, memberUid: String, role: String): AppResult<Unit>
    suspend fun upsertMilestone(
        projectId: String,
        milestoneId: String,
        title: String,
        dueEpochMs: Long,
        completed: Boolean,
    ): AppResult<Int>
}

interface ProjectEvidenceSubmissionRepository {
    fun observeSubmissions(collegeId: String, projectId: String): Flow<List<ProjectSubmission>>
    suspend fun uploadEvidenceFile(
        collegeId: String,
        projectId: String,
        versionTag: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
    ): AppResult<EvidenceFileItem>
    suspend fun submitEvidenceVersion(
        projectId: String,
        milestoneId: String,
        title: String,
        description: String,
        repoUrl: String,
        videoUrl: String,
        demoUrl: String,
        evidenceItems: List<EvidenceFileItem>,
        isResubmission: Boolean,
    ): AppResult<Int>
    suspend fun reviewSubmission(
        submissionId: String,
        decision: SubmissionStatus,
        feedback: String,
        evidenceInsufficient: Boolean,
    ): AppResult<String>
}

interface PeerEvaluationRepository {
    fun observeMyAssignments(collegeId: String, uid: String): Flow<List<PeerAssessmentAssignment>>
    fun observeAggregatedResults(collegeId: String, projectId: String): Flow<List<AggregatedAssessmentResult>>
    suspend fun submitConfidentialEvaluation(
        campaignId: String,
        projectId: String,
        submissionId: String,
        criterionScores: Map<String, Int>,
        writtenFeedback: String,
        improvementSuggestion: String,
    ): AppResult<Boolean>
    suspend fun fetchIndividualEvaluationsForFaculty(
        campaignId: String,
        projectId: String,
    ): AppResult<List<ConfidentialEvaluationView>>
}
