package com.prashna.app.domain.model

/**
 * PRASHNA Domain Models — Part 1 preserved & extended for Part 2
 * (Authentication, College Email Verification, Multi-College Ecosystem & RBAC).
 */
enum class AccountType {
    UNASSIGNED,
    STUDENT,
    FACULTY,
}

enum class VerificationStatus {
    UNVERIFIED,
    PENDING,
    VERIFIED,
    EXPIRED,
    REJECTED,
}

enum class FacultyApprovalStatus {
    NONE,
    PENDING_REVIEW,
    APPROVED,
    REJECTED,
}

enum class AcademicYear(val displayLabel: String) {
    UNSPECIFIED("Not set"),
    YEAR_1("1st Year"),
    YEAR_2("2nd Year"),
    YEAR_3("3rd Year"),
    YEAR_4("4th Year"),
    POSTGRADUATE("Postgraduate"),
    DOCTORAL("Doctoral"),
    FACULTY("Faculty"),
}

enum class MembershipStatus {
    ACTIVE,
    PENDING_APPROVAL,
    SUSPENDED,
}

data class UserProfile(
    val uid: String,
    val displayName: String,
    val photoUrl: String? = null,
    val bio: String = "",
    val collegeId: String = "",
    val collegeName: String = "",
    val departmentId: String = "",
    val department: String = "",
    val courseId: String = "",
    val courseName: String = "",
    val academicYear: AcademicYear = AcademicYear.UNSPECIFIED,
    val accountType: AccountType = AccountType.UNASSIGNED,
    val verificationStatus: VerificationStatus = VerificationStatus.UNVERIFIED,
    val facultyApprovalStatus: FacultyApprovalStatus = FacultyApprovalStatus.NONE,
    val facultyApproved: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val profileCompleted: Boolean = false,
) {
    val isEmailVerified: Boolean get() = verificationStatus == VerificationStatus.VERIFIED
    val isAuthorizedFaculty: Boolean
        get() = accountType == AccountType.FACULTY &&
            isEmailVerified &&
            facultyApproved &&
            facultyApprovalStatus == FacultyApprovalStatus.APPROVED
    val hasActiveRole: Boolean
        get() = (accountType == AccountType.STUDENT && isEmailVerified && collegeId.isNotBlank()) ||
            isAuthorizedFaculty
}

data class UserPrivatePii(
    val uid: String,
    val googleEmail: String,
    val collegeEmail: String,
    val emailVerified: Boolean,
    val institutionalDomain: String,
    val rollOrEmployeeId: String = "",
    val fcmToken: String? = null,
)

data class College(
    val collegeId: String,
    val code: String,
    val name: String,
    val city: String,
    val state: String = "",
    val requiresFacultyApproval: Boolean = true,
    val active: Boolean = true,
)

data class Department(
    val departmentId: String,
    val collegeId: String,
    val code: String,
    val name: String,
    val active: Boolean = true,
)

data class Course(
    val courseId: String,
    val collegeId: String,
    val departmentId: String,
    val code: String,
    val name: String,
    val durationYears: Int = 4,
    val active: Boolean = true,
)

data class InstitutionalDomain(
    val domain: String,
    val collegeId: String,
    val institutionName: String,
    val requiresFacultyAllowlist: Boolean,
    val active: Boolean,
)

data class CollegeMembership(
    val membershipId: String,
    val uid: String,
    val collegeId: String,
    val departmentId: String,
    val courseId: String = "",
    val academicYear: AcademicYear = AcademicYear.UNSPECIFIED,
    val role: AccountType,
    val status: MembershipStatus,
)

data class VerificationRequest(
    val requestId: String,
    val uid: String,
    val collegeId: String,
    val collegeEmail: String,
    val domain: String,
    val status: VerificationStatus,
    val attemptsRemaining: Int,
    val expiresAtEpochMs: Long,
    val resendAvailableAtEpochMs: Long,
)

data class FacultyApprovalRecord(
    val approvalId: String,
    val uid: String,
    val collegeId: String,
    val departmentId: String,
    val designation: String,
    val employeeId: String = "",
    val status: FacultyApprovalStatus,
    val reviewNotes: String = "",
)

data class AuthSignInOutcome(
    val profile: UserProfile,
    val isNewUser: Boolean,
)

data class DashboardModuleSlot(
    val id: String,
    val title: String,
    val subtitle: String,
    val partLabel: String,
    val facultyOnly: Boolean = false,
    val enabled: Boolean = false,
)

// -----------------------------------------------------------------------------
// Part 3-5 Reserved Contracts (Strictly College-Scoped)
// -----------------------------------------------------------------------------

data class QuestionPublic(
    val questionId: String,
    val collegeId: String,
    val courseId: String,
    val body: String,
    val status: String,
    val createdAtEpochMs: Long,
)

data class QuestionIdentity(
    val questionId: String,
    val collegeId: String,
    val courseId: String,
    val authorUid: String,
    val createdAtEpochMs: Long,
)

data class ProjectEvidence(
    val evidenceId: String,
    val collegeId: String,
    val projectId: String,
    val ownerUid: String,
    val storagePath: String,
    val approvalStatus: String,
    val approvedByFacultyUid: String? = null,
)

data class PeerAssessment(
    val assessmentId: String,
    val collegeId: String,
    val courseId: String,
    val reviewerUid: String,
    val revieweeUid: String,
    val status: String,
)
