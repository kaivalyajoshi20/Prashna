package com.prashna.app.domain.model

/**
 * PRASHNA Part 4 Domain Models — Project Assessment, Official Faculty Approval & Confidential Peer Evaluation.
 *
 * CRITICAL CONFIDENTIALITY CONTRACT:
 * `ConfidentialEvaluationView` and `AggregatedAssessmentResult` NEVER contain `evaluatorUid`,
 * evaluator email, or exact high-precision timestamps.
 */

enum class SubmissionStatus(val displayLabel: String) {
    DRAFT("Draft"),
    SUBMITTED("Submitted"),
    UNDER_REVIEW("Under Review"),
    ADDITIONAL_EVIDENCE_REQUIRED("Additional Evidence Required"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    RESUBMITTED("Resubmitted"),
}

data class ProjectRecord(
    val projectId: String,
    val collegeId: String,
    val departmentId: String,
    val departmentName: String,
    val subject: String,
    val semester: String,
    val title: String,
    val description: String,
    val objectives: List<String> = emptyList(),
    val isGroupProject: Boolean = false,
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val assignedFacultyUids: List<String> = emptyList(),
    val latestApprovalStatus: SubmissionStatus = SubmissionStatus.DRAFT,
    val milestoneCount: Int = 0,
    val completedMilestones: Int = 0,
    val submissionCount: Int = 0,
    val progressPercent: Int = 0,
    val deadlineEpochMs: Long = 0L,
    val archived: Boolean = false,
)

data class ProjectMember(
    val memberId: String,
    val projectId: String,
    val collegeId: String,
    val uid: String,
    val displayName: String,
    val role: String,
    val status: String = "ACTIVE",
)

data class ProjectMilestone(
    val milestoneId: String,
    val projectId: String,
    val collegeId: String,
    val title: String,
    val dueEpochMs: Long = 0L,
    val completed: Boolean = false,
)

data class EvidenceFileItem(
    val evidenceId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val storagePath: String,
    val sha256Checksum: String = "",
    val version: Int = 1,
) {
    val readableSize: String
        get() = when {
            sizeBytes >= 1024 * 1024 -> "${"%.1f".format(sizeBytes / (1024.0 * 1024.0))} MB"
            sizeBytes >= 1024 -> "${sizeBytes / 1024} KB"
            else -> "$sizeBytes B"
        }
}

data class ProjectSubmission(
    val submissionId: String,
    val projectId: String,
    val collegeId: String,
    val milestoneId: String = "",
    val version: Int = 1,
    val title: String,
    val description: String,
    val repoUrl: String = "",
    val videoUrl: String = "",
    val demoUrl: String = "",
    val evidenceCount: Int = 0,
    val status: SubmissionStatus = SubmissionStatus.SUBMITTED,
    val facultyFeedback: String = "",
    val officialApprovalGranted: Boolean = false,
    val evidenceInsufficient: Boolean = false,
    val createdAtEpochMs: Long = 0L,
)

data class AssessmentCriterion(
    val criterionId: String,
    val label: String,
    val weightPercent: Int,
    val maxScore: Int = 5,
)

data class PeerAssessmentAssignment(
    val assignmentId: String,
    val campaignId: String,
    val projectId: String,
    val projectTitle: String,
    val submissionId: String,
    val collegeId: String,
    val status: String, // PENDING | COMPLETED
    val deadlineEpochMs: Long = 0L,
)

/**
 * De-identified evaluation view visible ONLY to assigned faculty via audited Cloud Function.
 * Intentionally contains NO evaluatorUid, name, email, or exact millisecond timestamp.
 */
data class ConfidentialEvaluationView(
    val evaluationId: String,
    val overallScore: Double,
    val criterionScores: Map<String, Int>,
    val writtenFeedback: String,
    val improvementSuggestion: String,
    val submittedBucketMs: Long,
)

data class AggregatedAssessmentResult(
    val resultId: String,
    val campaignId: String,
    val projectId: String,
    val collegeId: String,
    val evaluationCount: Int,
    val minEvaluationsRequired: Int,
    val thresholdMet: Boolean,
    val averageOverallScore: Double = 0.0,
    val criterionAverages: Map<String, Double> = emptyMap(),
    val improvementSuggestions: List<String> = emptyList(),
)

data class ProjectActivityLog(
    val logId: String,
    val projectId: String,
    val collegeId: String,
    val action: String,
    val summary: String,
    val actorRole: String,
    val createdAtEpochMs: Long = 0L,
)
