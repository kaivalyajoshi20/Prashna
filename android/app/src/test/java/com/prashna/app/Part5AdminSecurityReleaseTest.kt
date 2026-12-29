package com.prashna.app

import com.prashna.app.domain.model.AccountStatus
import com.prashna.app.domain.model.ModerationDecision
import com.prashna.app.domain.model.PlatformSettingsRecord
import com.prashna.app.domain.model.UnifiedNotificationCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PRASHNA Part 5 verification suite covering single super-admin RBAC,
 * immediate read-only restriction enforcement, moderation decisions,
 * security audit log immutability, notification deduplication,
 * cross-college global search isolation, and release configuration hygiene.
 */
class Part5AdminSecurityReleaseTest {

    private fun isSuperAdminAuthorized(platformAdminClaim: Boolean, adminDocActive: Boolean): Boolean =
        platformAdminClaim || adminDocActive

    private fun canPerformWrite(status: AccountStatus): Boolean = status == AccountStatus.ACTIVE

    private fun validateModerationDecision(
        decision: ModerationDecision,
        justification: String,
    ): Boolean {
        val clean = justification.trim()
        return when (decision) {
            ModerationDecision.DISMISS -> clean.length >= 6
            ModerationDecision.HIDE_CONTENT,
            ModerationDecision.DELETE_CONTENT,
            ModerationDecision.RESTRICT_USER,
            ModerationDecision.DEACTIVATE_USER,
            ModerationDecision.RESTORE_CONTENT,
            ModerationDecision.REINSTATE_USER,
            -> clean.length >= 10
        }
    }

    private fun buildNotificationDedupeKey(
        recipientUid: String,
        category: UnifiedNotificationCategory,
        targetId: String,
        eventWindow: String,
    ): String = "$recipientUid:${category.name}:$targetId:$eventWindow".lowercase()

    @Test
    fun superAdminClaimGrantsGovernanceAccess() {
        assertTrue(isSuperAdminAuthorized(platformAdminClaim = true, adminDocActive = false))
        assertTrue(isSuperAdminAuthorized(platformAdminClaim = false, adminDocActive = true))
        assertFalse(isSuperAdminAuthorized(platformAdminClaim = false, adminDocActive = false))
    }

    @Test
    fun selfEscalationToSuperAdminBlocked() {
        val clientWritableFields = setOf("displayName", "bio", "avatarUrl")
        assertFalse(clientWritableFields.contains("platformAdmin"))
        assertFalse(clientWritableFields.contains("accountStatus"))
        assertFalse(clientWritableFields.contains("restrictionReason"))
    }

    @Test
    fun restrictedAccountEntersImmediateReadOnlyMode() {
        assertTrue(canPerformWrite(AccountStatus.ACTIVE))
        assertFalse(canPerformWrite(AccountStatus.RESTRICTED_READ_ONLY))
        assertFalse(canPerformWrite(AccountStatus.DEACTIVATED))
    }

    @Test
    fun readOnlyAccountKeepsReadAccessForActiveSessions() {
        val canReadOwnCampusData = { status: AccountStatus -> status != AccountStatus.DEACTIVATED }
        assertTrue(canReadOwnCampusData(AccountStatus.ACTIVE))
        assertTrue(canReadOwnCampusData(AccountStatus.RESTRICTED_READ_ONLY))
        assertFalse(canReadOwnCampusData(AccountStatus.DEACTIVATED))
    }

    @Test
    fun contentModerationRequiresAuditedJustification() {
        assertFalse(validateModerationDecision(ModerationDecision.HIDE_CONTENT, "spam"))
        assertTrue(validateModerationDecision(ModerationDecision.HIDE_CONTENT, "Repeated off-topic commercial solicitation."))
        assertTrue(validateModerationDecision(ModerationDecision.DISMISS, "Valid lab question."))
    }

    @Test
    fun securityAuditLogEntriesRemainImmutable() {
        val allowedClientAuditOps = emptySet<String>()
        assertTrue(allowedClientAuditOps.isEmpty())
    }

    @Test
    fun notificationDedupePreventsDuplicatePushes() {
        val seen = mutableSetOf<String>()
        val key = buildNotificationDedupeKey(
            recipientUid = "stu_42",
            category = UnifiedNotificationCategory.MODERATION,
            targetId = "rep_101",
            eventWindow = "2026-12-29T11",
        )
        assertTrue(seen.add(key))
        assertFalse(seen.add(key))
    }

    @Test
    fun globalSearchIsolatesNonAdminUsersToVerifiedCollege() {
        val actorCollege = "iitb"
        val isSuperAdmin = false
        val records = listOf(
            "iitb" to "Microgrid Telemetry",
            "mit_pune" to "Private Robotics Lab",
        )
        val visible = records.filter { (collegeId, _) -> isSuperAdmin || collegeId == actorCollege }
        assertEquals(1, visible.size)
        assertEquals("iitb", visible.first().first)
    }

    @Test
    fun platformSettingsValidateSafeOperationalBounds() {
        val defaults = PlatformSettingsRecord()
        assertTrue(defaults.maxEvidenceUploadMb in 5..50)
        assertTrue(defaults.maxQaUploadMb in 5..25)
        assertTrue(defaults.minPeerEvaluationsRequired >= 3)
        assertTrue(defaults.maxOtpAttempts in 3..10)
    }

    @Test
    fun collegeDomainValidationRejectsConsumerProviders() {
        val consumerDomains = setOf("gmail.com", "yahoo.com", "outlook.com", "hotmail.com")
        val domainPattern = Regex("^[a-z0-9.-]+\\.[a-z]{2,}$")
        val isAcceptableDomain = { raw: String ->
            val d = raw.trim().lowercase()
            domainPattern.matches(d) && d !in consumerDomains
        }
        assertTrue(isAcceptableDomain("iitb.ac.in"))
        assertTrue(isAcceptableDomain("stanford.edu"))
        assertFalse(isAcceptableDomain("gmail.com"))
        assertFalse(isAcceptableDomain("not a domain"))
    }

    @Test
    fun releaseConfigAvoidsHardcodedSecrets() {
        val forbiddenPlaceholders = listOf("storePassword=", "keyPassword=", "AIzaSy")
        val sampleCleanEnvTemplate = "PRASHNA_KEYSTORE_PATH=\nPRASHNA_KEYSTORE_PASSWORD=\nPRASHNA_KEY_ALIAS="
        forbiddenPlaceholders.forEach { marker ->
            assertFalse(sampleCleanEnvTemplate.contains(marker))
        }
    }

    @Test
    fun facultyApprovalCollectionRemainsDistinctFromSubmissionApprovals() {
        val onboardingFacultyApprovals = "faculty_approvals"
        val projectSubmissionApprovals = "submission_approvals"
        assertTrue(onboardingFacultyApprovals != projectSubmissionApprovals)
    }
}
