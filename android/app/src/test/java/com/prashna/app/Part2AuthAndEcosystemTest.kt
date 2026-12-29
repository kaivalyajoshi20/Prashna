package com.prashna.app

import com.prashna.app.core.security.AuthSessionState
import com.prashna.app.core.validation.Validators
import com.prashna.app.domain.model.AcademicYear
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.FacultyApprovalStatus
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.model.VerificationStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests covering Part 2's 12 required verification scenarios.
 */
class Part2AuthAndEcosystemTest {

    @Test
    fun `01 new Google registration requires separate college email verification`() {
        val newlyRegistered = UserProfile(
            uid = "new_google_001",
            displayName = "Riya Sharma",
            verificationStatus = VerificationStatus.UNVERIFIED,
        )
        val state = AuthSessionState.resolve(isSignedIn = true, onboardingCompleted = true, profile = newlyRegistered)
        assertTrue(state is AuthSessionState.VerificationRequired)
    }

    @Test
    fun `02 existing verified student logs directly into dashboard`() {
        val existingStudent = UserProfile(
            uid = "stu_001",
            displayName = "Aarav Kulkarni",
            collegeId = "iitb",
            departmentId = "cse",
            courseId = "btech_cs",
            academicYear = AcademicYear.YEAR_3,
            accountType = AccountType.STUDENT,
            verificationStatus = VerificationStatus.VERIFIED,
            onboardingCompleted = true,
            profileCompleted = true,
        )
        val state = AuthSessionState.resolve(isSignedIn = true, onboardingCompleted = true, profile = existingStudent)
        assertTrue(state is AuthSessionState.Authenticated)
    }

    @Test
    fun `03 valid college email and 6 digit OTP pass client validation`() {
        assertTrue(Validators.validateCollegeEmail("aarav@campus.ac.in").isValid)
        assertTrue(Validators.validateVerificationCode("482910").isValid)
    }

    @Test
    fun `04 invalid consumer email is rejected`() {
        assertFalse(Validators.validateCollegeEmail("student@gmail.com").isValid)
    }

    @Test
    fun `05 expired verification status routes back to verification gate`() {
        val expiredUser = UserProfile(
            uid = "stu_expired",
            displayName = "Dev Patel",
            verificationStatus = VerificationStatus.EXPIRED,
        )
        val state = AuthSessionState.resolve(isSignedIn = true, onboardingCompleted = true, profile = expiredUser)
        assertTrue(state is AuthSessionState.VerificationRequired)
    }

    @Test
    fun `06 verified student without onboarding routes to role selection`() {
        val verifiedOnly = UserProfile(
            uid = "stu_002",
            displayName = "Neha Joshi",
            verificationStatus = VerificationStatus.VERIFIED,
            onboardingCompleted = false,
        )
        assertTrue(AuthSessionState.resolve(true, true, verifiedOnly) is AuthSessionState.RoleSelectionRequired)
    }

    @Test
    fun `07 faculty onboarding pending admin review stays gated`() {
        val pendingFaculty = UserProfile(
            uid = "fac_001",
            displayName = "Dr. Rao",
            collegeId = "iitb",
            accountType = AccountType.UNASSIGNED,
            verificationStatus = VerificationStatus.VERIFIED,
            facultyApprovalStatus = FacultyApprovalStatus.PENDING_REVIEW,
            facultyApproved = false,
            onboardingCompleted = true,
        )
        assertTrue(AuthSessionState.resolve(true, true, pendingFaculty) is AuthSessionState.FacultyApprovalPending)
    }

    @Test
    fun `08 completed onboarding without profile creation routes to profile creation`() {
        val needsProfile = UserProfile(
            uid = "stu_003",
            displayName = "Kabir Sen",
            collegeId = "iitb",
            accountType = AccountType.STUDENT,
            verificationStatus = VerificationStatus.VERIFIED,
            onboardingCompleted = true,
            profileCompleted = false,
        )
        assertTrue(AuthSessionState.resolve(true, true, needsProfile) is AuthSessionState.ProfileCreationRequired)
    }

    @Test
    fun `09 profile editing rejects oversized bio and empty name`() {
        assertFalse(Validators.validateDisplayName("A").isValid)
        assertFalse(Validators.validateBio("x".repeat(301)).isValid)
        assertTrue(Validators.validateBio("Systems & ML undergraduate").isValid)
    }

    @Test
    fun `10 logout resets session state to unauthenticated`() {
        val state = AuthSessionState.resolve(isSignedIn = false, onboardingCompleted = true, profile = null)
        assertTrue(state is AuthSessionState.Unauthenticated)
    }

    @Test
    fun `11 unauthorized faculty self-escalation is blocked`() {
        val spoofedFaculty = UserProfile(
            uid = "spoof_001",
            displayName = "Mallory",
            collegeId = "iitb",
            accountType = AccountType.FACULTY,
            verificationStatus = VerificationStatus.VERIFIED,
            facultyApprovalStatus = FacultyApprovalStatus.NONE,
            facultyApproved = false,
            onboardingCompleted = true,
            profileCompleted = true,
        )
        assertFalse(spoofedFaculty.isAuthorizedFaculty)
        assertTrue(AuthSessionState.resolve(true, true, spoofedFaculty) is AuthSessionState.FacultyApprovalPending)
    }

    @Test
    fun `12 cross-college access is denied`() {
        val iitbStudent = UserProfile(
            uid = "stu_iitb",
            displayName = "Aarav",
            collegeId = "iitb",
            accountType = AccountType.STUDENT,
            verificationStatus = VerificationStatus.VERIFIED,
            onboardingCompleted = true,
            profileCompleted = true,
        )
        assertTrue(AuthSessionState.canAccessCollege(iitbStudent, "iitb"))
        assertFalse(AuthSessionState.canAccessCollege(iitbStudent, "mit_pune"))
    }
}
