package com.prashna.app.data.repository

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.validation.ProjectValidators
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
import com.prashna.app.domain.repository.PeerEvaluationRepository
import com.prashna.app.domain.repository.ProjectEvidenceSubmissionRepository
import com.prashna.app.domain.repository.ProjectManagementRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseProjectManagementRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : ProjectManagementRepository {

    override fun observeMyProjects(collegeId: String, uid: String): Flow<List<ProjectRecord>> = callbackFlow {
        val reg = firestore.collection("projects")
            .whereEqualTo("collegeId", collegeId)
            .whereArrayContains("memberUids", uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, _ ->
                trySend(snap?.documents?.map { it.toProjectRecord() } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    override fun observeFacultyAssignedProjects(collegeId: String, facultyUid: String): Flow<List<ProjectRecord>> = callbackFlow {
        val reg = firestore.collection("projects")
            .whereEqualTo("collegeId", collegeId)
            .whereArrayContains("assignedFacultyUids", facultyUid)
            .addSnapshotListener { snap, _ ->
                trySend(snap?.documents?.map { it.toProjectRecord() } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    override fun observeProjectMembers(collegeId: String, projectId: String): Flow<List<ProjectMember>> = callbackFlow {
        val reg = firestore.collection("project_members")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("projectId", projectId)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    ProjectMember(
                        memberId = d.id,
                        projectId = d.getString("projectId").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        uid = d.getString("uid").orEmpty(),
                        displayName = d.getString("displayName") ?: "Student",
                        role = d.getString("role") ?: "MEMBER",
                        status = d.getString("status") ?: "ACTIVE",
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeProjectMilestones(collegeId: String, projectId: String): Flow<List<ProjectMilestone>> = callbackFlow {
        val reg = firestore.collection("project_milestones")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("projectId", projectId)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    ProjectMilestone(
                        milestoneId = d.id,
                        projectId = d.getString("projectId").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        title = d.getString("title").orEmpty(),
                        dueEpochMs = d.getLong("dueEpochMs") ?: 0L,
                        completed = d.getBoolean("completed") ?: false,
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeProjectActivity(collegeId: String, projectId: String): Flow<List<ProjectActivityLog>> = callbackFlow {
        val reg = firestore.collection("project_activity_logs")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("projectId", projectId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    ProjectActivityLog(
                        logId = d.id,
                        projectId = d.getString("projectId").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        action = d.getString("action").orEmpty(),
                        summary = d.getString("summary").orEmpty(),
                        actorRole = d.getString("actorRole").orEmpty(),
                        createdAtEpochMs = d.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun createProject(
        collegeId: String,
        title: String,
        description: String,
        subject: String,
        departmentId: String,
        semester: String,
        objectives: List<String>,
        isGroupProject: Boolean,
        deadlineEpochMs: Long,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("createProject").call(
            mapOf(
                "collegeId" to collegeId,
                "title" to title.trim(),
                "description" to description.trim(),
                "subject" to subject.trim(),
                "departmentId" to departmentId,
                "semester" to semester.trim(),
                "objectives" to objectives,
                "isGroupProject" to isGroupProject,
                "deadlineEpochMs" to deadlineEpochMs,
            ),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["projectId"] as? String ?: "")
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to create project.", it) }

    override suspend fun addTeamMember(projectId: String, memberUid: String, role: String): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("addProjectMember").call(
            mapOf("projectId" to projectId, "memberUid" to memberUid.trim(), "role" to role.trim()),
        ).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to add team member.", it) }

    override suspend fun upsertMilestone(
        projectId: String,
        milestoneId: String,
        title: String,
        dueEpochMs: Long,
        completed: Boolean,
    ): AppResult<Int> = runCatching {
        val res = functions.getHttpsCallable("upsertProjectMilestone").call(
            mapOf(
                "projectId" to projectId,
                "milestoneId" to milestoneId,
                "title" to title.trim(),
                "dueEpochMs" to dueEpochMs,
                "completed" to completed,
            ),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success((data["progressPercent"] as? Number)?.toInt() ?: 0)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to update milestone.", it) }
}

@Singleton
class FirebaseProjectEvidenceSubmissionRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val functions: FirebaseFunctions,
) : ProjectEvidenceSubmissionRepository {

    override fun observeSubmissions(collegeId: String, projectId: String): Flow<List<ProjectSubmission>> = callbackFlow {
        val reg = firestore.collection("project_submissions")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("projectId", projectId)
            .orderBy("version", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    val statusName = d.getString("status") ?: "SUBMITTED"
                    ProjectSubmission(
                        submissionId = d.id,
                        projectId = d.getString("projectId").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        milestoneId = d.getString("milestoneId").orEmpty(),
                        version = (d.getLong("version") ?: 1L).toInt(),
                        title = d.getString("title").orEmpty(),
                        description = d.getString("description").orEmpty(),
                        repoUrl = d.getString("repoUrl").orEmpty(),
                        videoUrl = d.getString("videoUrl").orEmpty(),
                        demoUrl = d.getString("demoUrl").orEmpty(),
                        evidenceCount = (d.getLong("evidenceCount") ?: 0L).toInt(),
                        status = runCatching { SubmissionStatus.valueOf(statusName) }.getOrDefault(SubmissionStatus.SUBMITTED),
                        facultyFeedback = d.getString("facultyFeedback").orEmpty(),
                        officialApprovalGranted = d.getBoolean("officialApprovalGranted") ?: false,
                        evidenceInsufficient = d.getBoolean("evidenceInsufficient") ?: false,
                        createdAtEpochMs = d.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun uploadEvidenceFile(
        collegeId: String,
        projectId: String,
        versionTag: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
    ): AppResult<EvidenceFileItem> {
        val validation = ProjectValidators.validateEvidenceFile(fileName, mimeType, bytes.size.toLong(), 0)
        if (validation != null) return AppResult.Error(validation)

        return runCatching {
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            val path = "evidence/$collegeId/$projectId/$versionTag/$safeName"
            val checksum = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it) }

            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .setCustomMetadata("collegeId", collegeId)
                .setCustomMetadata("projectId", projectId)
                .setCustomMetadata("sha256", checksum)
                .build()

            storage.reference.child(path).putBytes(bytes, metadata).await()
            AppResult.Success(
                EvidenceFileItem(
                    evidenceId = UUID.randomUUID().toString(),
                    fileName = safeName,
                    mimeType = mimeType,
                    sizeBytes = bytes.size.toLong(),
                    storagePath = path,
                    sha256Checksum = checksum,
                ),
            )
        }.getOrElse { AppResult.Error(it.localizedMessage ?: "Evidence upload failed.", it) }
    }

    override suspend fun submitEvidenceVersion(
        projectId: String,
        milestoneId: String,
        title: String,
        description: String,
        repoUrl: String,
        videoUrl: String,
        demoUrl: String,
        evidenceItems: List<EvidenceFileItem>,
        isResubmission: Boolean,
    ): AppResult<Int> = runCatching {
        val res = functions.getHttpsCallable("submitProjectEvidence").call(
            mapOf(
                "projectId" to projectId,
                "milestoneId" to milestoneId,
                "title" to title.trim(),
                "description" to description.trim(),
                "repoUrl" to repoUrl.trim(),
                "videoUrl" to videoUrl.trim(),
                "demoUrl" to demoUrl.trim(),
                "isResubmission" to isResubmission,
                "evidenceItems" to evidenceItems.map {
                    mapOf(
                        "fileName" to it.fileName,
                        "mimeType" to it.mimeType,
                        "sizeBytes" to it.sizeBytes,
                        "storagePath" to it.storagePath,
                        "sha256Checksum" to it.sha256Checksum,
                    )
                },
            ),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success((data["version"] as? Number)?.toInt() ?: 1)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to submit evidence.", it) }

    override suspend fun reviewSubmission(
        submissionId: String,
        decision: SubmissionStatus,
        feedback: String,
        evidenceInsufficient: Boolean,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("reviewProjectSubmission").call(
            mapOf(
                "submissionId" to submissionId,
                "decision" to decision.name,
                "feedback" to feedback.trim(),
                "evidenceInsufficient" to evidenceInsufficient,
            ),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["approvalId"] as? String ?: "")
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to record faculty decision.", it) }
}

@Singleton
class FirebasePeerEvaluationRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : PeerEvaluationRepository {

    override fun observeMyAssignments(collegeId: String, uid: String): Flow<List<PeerAssessmentAssignment>> = callbackFlow {
        val reg = firestore.collection("peer_assessment_assignments")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("evaluatorUid", uid)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    PeerAssessmentAssignment(
                        assignmentId = d.id,
                        campaignId = d.getString("campaignId").orEmpty(),
                        projectId = d.getString("projectId").orEmpty(),
                        projectTitle = d.getString("projectTitle") ?: "Assigned Project",
                        submissionId = d.getString("submissionId").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        status = d.getString("status") ?: "PENDING",
                        deadlineEpochMs = d.getLong("deadlineEpochMs") ?: 0L,
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeAggregatedResults(collegeId: String, projectId: String): Flow<List<AggregatedAssessmentResult>> = callbackFlow {
        val reg = firestore.collection("assessment_results")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("projectId", projectId)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    @Suppress("UNCHECKED_CAST")
                    val critRaw = d.get("criterionAverages") as? Map<String, Number> ?: emptyMap()
                    AggregatedAssessmentResult(
                        resultId = d.id,
                        campaignId = d.getString("campaignId").orEmpty(),
                        projectId = d.getString("projectId").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        evaluationCount = (d.getLong("evaluationCount") ?: 0L).toInt(),
                        minEvaluationsRequired = (d.getLong("minEvaluationsRequired") ?: 3L).toInt(),
                        thresholdMet = d.getBoolean("thresholdMet") ?: false,
                        averageOverallScore = d.getDouble("averageOverallScore") ?: 0.0,
                        criterionAverages = critRaw.mapValues { it.value.toDouble() },
                        improvementSuggestions = (d.get("improvementSuggestions") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun submitConfidentialEvaluation(
        campaignId: String,
        projectId: String,
        submissionId: String,
        criterionScores: Map<String, Int>,
        writtenFeedback: String,
        improvementSuggestion: String,
    ): AppResult<Boolean> = runCatching {
        val res = functions.getHttpsCallable("submitPeerEvaluation").call(
            mapOf(
                "campaignId" to campaignId,
                "projectId" to projectId,
                "submissionId" to submissionId,
                "criterionScores" to criterionScores,
                "writtenFeedback" to writtenFeedback.trim(),
                "improvementSuggestion" to improvementSuggestion.trim(),
            ),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["thresholdMet"] as? Boolean ?: false)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to submit evaluation.", it) }

    override suspend fun fetchIndividualEvaluationsForFaculty(
        campaignId: String,
        projectId: String,
    ): AppResult<List<ConfidentialEvaluationView>> = runCatching {
        val res = functions.getHttpsCallable("getIndividualPeerEvaluationsForFaculty").call(
            mapOf("campaignId" to campaignId, "projectId" to projectId),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        val rawList = data["evaluations"] as? List<Map<String, Any?>> ?: emptyList()
        AppResult.Success(
            rawList.map { entry ->
                @Suppress("UNCHECKED_CAST")
                val scores = (entry["criterionScores"] as? Map<String, Number> ?: emptyMap())
                    .mapValues { it.value.toInt() }
                ConfidentialEvaluationView(
                    evaluationId = entry["evaluationId"] as? String ?: "",
                    overallScore = (entry["overallScore"] as? Number)?.toDouble() ?: 0.0,
                    criterionScores = scores,
                    writtenFeedback = entry["writtenFeedback"] as? String ?: "",
                    improvementSuggestion = entry["improvementSuggestion"] as? String ?: "",
                    submittedBucketMs = (entry["submittedBucketMs"] as? Number)?.toLong() ?: 0L,
                )
            },
        )
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Not authorized to view individual evaluations.", it) }
}

private fun DocumentSnapshot.toProjectRecord(): ProjectRecord {
    val statusStr = getString("latestApprovalStatus") ?: "DRAFT"
    return ProjectRecord(
        projectId = id,
        collegeId = getString("collegeId").orEmpty(),
        departmentId = getString("departmentId").orEmpty(),
        departmentName = getString("departmentName").orEmpty(),
        subject = getString("subject").orEmpty(),
        semester = getString("semester").orEmpty(),
        title = getString("title").orEmpty(),
        description = getString("description").orEmpty(),
        objectives = (get("objectives") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        isGroupProject = getBoolean("isGroupProject") ?: false,
        ownerUid = getString("ownerUid").orEmpty(),
        memberUids = (get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        assignedFacultyUids = (get("assignedFacultyUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
        latestApprovalStatus = runCatching { SubmissionStatus.valueOf(statusStr) }.getOrDefault(SubmissionStatus.DRAFT),
        milestoneCount = (getLong("milestoneCount") ?: 0L).toInt(),
        completedMilestones = (getLong("completedMilestones") ?: 0L).toInt(),
        submissionCount = (getLong("submissionCount") ?: 0L).toInt(),
        progressPercent = (getLong("progressPercent") ?: 0L).toInt(),
        deadlineEpochMs = getLong("deadlineEpochMs") ?: 0L,
        archived = getBoolean("archived") ?: false,
    )
}
