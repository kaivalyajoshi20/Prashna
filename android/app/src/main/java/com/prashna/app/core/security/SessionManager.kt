package com.prashna.app.core.security

import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.FacultyApprovalStatus
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.model.VerificationStatus

/**
 * Authoritative navigation & RBAC session state machine derived from backend-synced profile state.
 * Preserves Part 1 contracts while adding Part 2 onboarding, college verification, and faculty review gates.
 */
sealed interface AuthSessionState {
    data object Initializing : AuthSessionState
    data object OnboardingRequired : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class VerificationRequired(val profile: UserProfile) : AuthSessionState
    data class RoleSelectionRequired(val profile: UserProfile) : AuthSessionState
    data class ProfileCreationRequired(val profile: UserProfile) : AuthSessionState
    data class FacultyApprovalPending(val profile: UserProfile) : AuthSessionState
    data class Authenticated(val profile: UserProfile) : AuthSessionState

    companion object {
        fun resolve(
            isSignedIn: Boolean,
            onboardingCompleted: Boolean,
            profile: UserProfile?,
        ): AuthSessionState {
            if (!isSignedIn) {
                return if (onboardingCompleted) Unauthenticated else OnboardingRequired
            }
            if (profile == null) {
                return Initializing
            }
            // Google Sign-In alone NEVER establishes college membership.
            if (profile.verificationStatus != VerificationStatus.VERIFIED) {
                return VerificationRequired(profile)
            }
            // Prevent unapproved faculty self-escalation.
            if (profile.facultyApprovalStatus == FacultyApprovalStatus.PENDING_REVIEW ||
                (profile.accountType == AccountType.FACULTY && !profile.facultyApproved)
            ) {
                return FacultyApprovalPending(profile)
            }
            if (!profile.onboardingCompleted || profile.accountType == AccountType.UNASSIGNED || profile.collegeId.isBlank()) {
                return RoleSelectionRequired(profile)
            }
            if (!profile.profileCompleted) {
                return ProfileCreationRequired(profile)
            }
            return Authenticated(profile)
        }

        /**
         * Guards cross-college access in client-side navigation before Firestore rules enforce it server-side.
         */
        fun canAccessCollege(profile: UserProfile?, targetCollegeId: String): Boolean {
            if (profile == null || targetCollegeId.isBlank()) return false
            return profile.isEmailVerified &&
                profile.collegeId.isNotBlank() &&
                profile.collegeId == targetCollegeId &&
                profile.hasActiveRole
        }
    }
}
