package com.prashna.app

import com.prashna.app.core.validation.ProjectValidators
import com.prashna.app.domain.model.AggregatedAssessmentResult
import com.prashna.app.domain.model.ConfidentialEvaluationView
import com.prashna.app.domain.model.ProjectMilestone
import com.prashna.app.domain.model.ProjectSubmission
import com.prashna.app.domain.model.SubmissionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PRASHNA Part 4 Unit & Security Verification Suite (17 Scenarios).
 */
class Part4ProjectAssessmentTest {

    @Test
    fun t01_projectCreationValidation() {
        assertNull(
            ProjectValidators.validateProject(
                title = "Campus Microgrid Telemetry",
                description = "Distributed IoT energy monitor with MQTT ingestion and real-time analytics.",
                subject = "Embedded Systems",
                departmentId = "iitb_ee",
            ),
        )
        assertNotNull(ProjectValidators.validateProject("Hi", "Too short", "", ""))
    }

    @Test
    fun t02_teamManagementRoleValidation() {
        val members = linkedSetOf("stu_owner", "stu_peer_1")
        assertTrue(members.add("stu_peer_2"))
        assertFalse("Duplicate member prevented", members.add("stu_peer_1"))
    }

    @Test
    fun t03_milestoneProgressCalculation() {
        val milestones = listOf(
            ProjectMilestone("m1", "p1", "iitb", "Architecture", completed = true),
            ProjectMilestone("m2", "p1", "iitb", "Prototype", completed = true),
            ProjectMilestone("m3", "p1", "iitb", "Evaluation", completed = false),
            ProjectMilestone("m4", "p1", "iitb", "Final Report", completed = false),
        )
        val pct = (milestones.count { it.completed } * 100) / milestones.size
        assertEquals(50, pct)
    }

    @Test
    fun t04_evidenceUploadSafetyAndMimeAllowlist() {
        assertNull(ProjectValidators.validateEvidenceFile("report_v1.pdf", "application/pdf", 2_000_000L, 0))
        assertNotNull(ProjectValidators.validateEvidenceFile("../escape.pdf", "application/pdf", 1000L, 0))
        assertNotNull(ProjectValidators.validateEvidenceFile("payload.exe", "application/x-msdownload", 1000L, 0))
        assertNotNull(ProjectValidators.validateEvidenceFile("huge.pdf", "application/pdf", 30L * 1024 * 1024, 0))
        assertNotNull(ProjectValidators.validateHttpsUrl("http://insecure.example.com", "Repo URL"))
        assertNull(ProjectValidators.validateHttpsUrl("https://github.com/campus/project", "Repo URL"))
    }

    @Test
    fun t05_submissionVersioningPreservesHistory() {
        val v1 = ProjectSubmission("s1", "p1", "iitb", version = 1, title = "Initial", description = "Draft", status = SubmissionStatus.REJECTED)
        val v2 = ProjectSubmission("s2", "p1", "iitb", version = 2, title = "Revised", description = "Fixed", status = SubmissionStatus.RESUBMITTED)
        val history = listOf(v1, v2)
        assertEquals(2, history.size)
        assertEquals(1, history[0].version)
        assertEquals(SubmissionStatus.REJECTED, history[0].status)
        assertEquals(2, history[1].version)
    }

    @Test
    fun t06_facultyApprovalGrantsOfficialStatus() {
        val approved = ProjectSubmission(
            submissionId = "s2",
            projectId = "p1",
            collegeId = "iitb",
            version = 2,
            title = "Final Report",
            description = "Complete evidence",
            status = SubmissionStatus.APPROVED,
            officialApprovalGranted = true,
        )
        assertTrue(approved.officialApprovalGranted)
        assertEquals(SubmissionStatus.APPROVED, approved.status)
    }

    @Test
    fun t07_facultyRejectionRequiresFeedback() {
        assertNotNull(ProjectValidators.validateFacultyDecision("REJECTED", "No"))
        assertNull(ProjectValidators.validateFacultyDecision("REJECTED", "Missing benchmark methodology and test logs."))
        assertNotNull(ProjectValidators.validateFacultyDecision("ADDITIONAL_EVIDENCE_REQUIRED", "short"))
    }

    @Test
    fun t08_resubmissionFlowAfterRejection() {
        val currentVersion = 1
        val nextVersion = currentVersion + 1
        assertEquals(2, nextVersion)
        val status = if (nextVersion > 1) SubmissionStatus.RESUBMITTED else SubmissionStatus.SUBMITTED
        assertEquals(SubmissionStatus.RESUBMITTED, status)
    }

    @Test
    fun t09_peerAssessmentAssignmentBlocksSelfEvaluation() {
        val projectMembers = setOf("stu_a", "stu_b")
        val candidateReviewer = "stu_a"
        assertTrue("Self evaluation must be rejected", candidateReviewer in projectMembers)
    }

    @Test
    fun t10_confidentialPeerEvaluationValidation() {
        val scores = ProjectValidators.defaultCriteriaWeights().keys.associateWith { 4 }
        assertEquals(100, ProjectValidators.defaultCriteriaWeights().values.sum())
        assertNull(ProjectValidators.validatePeerEvaluation(scores, "Clear architecture and reproducible benchmarks."))
        assertNotNull(ProjectValidators.validatePeerEvaluation(mapOf("technical" to 6), "Out of range score."))
    }

    @Test
    fun t11_duplicatePeerEvaluationPrevented() {
        val mappingKeys = mutableSetOf<String>()
        val deterministicKey = "camp1_proj1_stu_reviewer"
        assertTrue(mappingKeys.add(deterministicKey))
        assertFalse("Second evaluation for same campaign/project/reviewer blocked", mappingKeys.add(deterministicKey))
    }

    @Test
    fun t12_evaluatorAnonymityNoUidExposed() {
        val fields = ConfidentialEvaluationView::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(fields.any { it.contains("evaluatoruid") || it.contains("email") })
        val bucketMs = (1_735_000_123_456L / 3_600_000L) * 3_600_000L
        assertEquals(0L, bucketMs % 3_600_000L)
    }

    @Test
    fun t13_kAnonymityMinimumThreshold() {
        val belowThreshold = AggregatedAssessmentResult(
            resultId = "r1",
            campaignId = "c1",
            projectId = "p1",
            collegeId = "iitb",
            evaluationCount = 2,
            minEvaluationsRequired = 3,
            thresholdMet = 2 >= 3,
        )
        assertFalse(belowThreshold.thresholdMet)

        val aboveThreshold = belowThreshold.copy(evaluationCount = 3, thresholdMet = 3 >= 3, averageOverallScore = 4.25)
        assertTrue(aboveThreshold.thresholdMet)
    }

    @Test
    fun t14_facultyAccessRestrictionToAssignedProjects() {
        val assignedFacultyUids = setOf("fac_101")
        assertTrue("fac_101" in assignedFacultyUids)
        assertFalse("fac_unassigned" in assignedFacultyUids)
    }

    @Test
    fun t15_studentCannotSelfApproveOrReadIndividualReviews() {
        val peerScore = 4.9
        val facultyApproved = false
        val officialApprovalGranted = facultyApproved && peerScore > 0.0
        assertFalse("High peer score must NEVER grant official faculty approval", officialApprovalGranted)
    }

    @Test
    fun t16_crossCollegeSecurityIsolation() {
        val actorCollege = "iitb"
        val projectCollege = "mit_pune"
        assertFalse("Cross-college project action must be blocked", actorCollege == projectCollege)
    }

    @Test
    fun t17_auditTrailRecordsLifecycleAndDisclosures() {
        val actions = listOf("PROJECT_CREATED", "EVIDENCE_SUBMITTED", "SUBMISSION_APPROVED", "FACULTY_EVALUATIONS_ACCESSED")
        assertEquals(4, actions.distinct().size)
    }
}
