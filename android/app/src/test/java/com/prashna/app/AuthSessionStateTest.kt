package com.prashna.app

import com.prashna.app.core.security.AuthSessionState
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.FacultyApprovalStatus
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.model.VerificationStatus
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSessionStateTest {

    @Test
    fun `routes new signed-out user to onboarding`() {
        val state = AuthSessionState.resolve(
            isSignedIn = false,
            onboardingCompleted = false,
            profile = null,
        )
        assertTrue(state is AuthSessionState.OnboardingRequired)
    }

    @Test
    fun `blocks unverified user behind verification gate`() {
        val profile = UserProfile(
            uid = "u123456",
            displayName = "Test Student",
            verificationStatus = VerificationStatus.PENDING,
        )
        val state = AuthSessionState.resolve(isSignedIn = true, onboardingCompleted = true, profile = profile)
        assertTrue(state is AuthSessionState.VerificationRequired)
    }

    @Test
    fun `gates faculty without server approval`() {
        val profile = UserProfile(
            uid = "f123456",
            displayName = "Dr. Rao",
            collegeId = "iitb",
            accountType = AccountType.FACULTY,
            verificationStatus = VerificationStatus.VERIFIED,
            facultyApprovalStatus = FacultyApprovalStatus.PENDING_REVIEW,
            facultyApproved = false,
            onboardingCompleted = true,
        )
        val state = AuthSessionState.resolve(isSignedIn = true, onboardingCompleted = true, profile = profile)
        assertTrue(state is AuthSessionState.FacultyApprovalPending)
    }

    @Test
    fun `allows verified approved faculty into authenticated dashboard`() {
        val profile = UserProfile(
            uid = "f123456",
            displayName = "Dr. Rao",
            collegeId = "iitb",
            accountType = AccountType.FACULTY,
            verificationStatus = VerificationStatus.VERIFIED,
            facultyApprovalStatus = FacultyApprovalStatus.APPROVED,
            facultyApproved = true,
            onboardingCompleted = true,
            profileCompleted = true,
        )
        val state = AuthSessionState.resolve(isSignedIn = true, onboardingCompleted = true, profile = profile)
        assertTrue(state is AuthSessionState.Authenticated)
    }
}
