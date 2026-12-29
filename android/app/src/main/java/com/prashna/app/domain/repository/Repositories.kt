package com.prashna.app.domain.repository

import com.prashna.app.core.common.AppResult
import com.prashna.app.domain.model.AcademicYear
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.AuthSignInOutcome
import com.prashna.app.domain.model.College
import com.prashna.app.domain.model.CollegeMembership
import com.prashna.app.domain.model.Course
import com.prashna.app.domain.model.Department
import com.prashna.app.domain.model.FacultyApprovalRecord
import com.prashna.app.domain.model.InstitutionalDomain
import com.prashna.app.domain.model.PeerAssessment
import com.prashna.app.domain.model.ProjectEvidence
import com.prashna.app.domain.model.QuestionIdentity
import com.prashna.app.domain.model.QuestionPublic
import com.prashna.app.domain.model.UserPrivatePii
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.model.VerificationRequest
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUserId: Flow<String?>
    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<AuthSignInOutcome>
    suspend fun signOut(): AppResult<Unit>
    fun isSignedIn(): Boolean
}

interface UserRepository {
    fun observeUserProfile(uid: String): Flow<UserProfile?>
    fun observePrivatePii(uid: String): Flow<UserPrivatePii?>
    suspend fun updateProfileBasics(
        uid: String,
        displayName: String,
        bio: String = "",
        photoUrl: String? = null,
        markProfileCompleted: Boolean = false,
    ): AppResult<Unit>
    suspend fun syncFcmToken(uid: String, token: String): AppResult<Unit>
}

interface VerificationRepository {
    fun observeVerificationRequest(uid: String): Flow<VerificationRequest?>
    fun observeFacultyApproval(uid: String, collegeId: String): Flow<FacultyApprovalRecord?>
    suspend fun fetchApprovedDomains(): AppResult<List<InstitutionalDomain>>
    suspend fun requestCollegeEmailVerification(collegeEmail: String): AppResult<String>
    suspend fun confirmCollegeEmailCode(collegeEmail: String, code: String): AppResult<UserProfile>
    suspend fun completeStudentOnboarding(
        fullName: String,
        departmentId: String,
        courseId: String,
        academicYear: AcademicYear,
        rollNumber: String = "",
    ): AppResult<UserProfile>
    suspend fun submitFacultyOnboarding(
        fullName: String,
        departmentId: String,
        designation: String,
        employeeId: String = "",
        credentialStoragePath: String = "",
    ): AppResult<UserProfile>
}

interface CollegeEcosystemRepository {
    suspend fun fetchActiveColleges(): AppResult<List<College>>
    suspend fun fetchDepartmentsForCollege(collegeId: String): AppResult<List<Department>>
    suspend fun fetchCoursesForDepartment(collegeId: String, departmentId: String): AppResult<List<Course>>
    fun observeUserMembership(uid: String, collegeId: String): Flow<CollegeMembership?>
}

interface ProfileStorageRepository {
    suspend fun uploadAvatar(uid: String, bytes: ByteArray, mimeType: String): AppResult<String>
    suspend fun uploadFacultyCredential(
        collegeId: String,
        uid: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
    ): AppResult<String>
}

interface NotificationRepository {
    suspend fun fetchCurrentToken(): AppResult<String>
    suspend fun subscribeCampusTopic(topic: String): AppResult<Unit>
    suspend fun unsubscribeCampusTopic(topic: String): AppResult<Unit>
}

// Reserved repository contracts for Parts 3-5
interface QuestionRepository {
    fun observeCourseQuestions(collegeId: String, courseId: String): Flow<List<QuestionPublic>>
    suspend fun revealAuthorForAuthorizedFaculty(questionId: String): AppResult<QuestionIdentity>
}

interface EvidenceRepository {
    fun observeProjectEvidence(collegeId: String, projectId: String): Flow<List<ProjectEvidence>>
}

interface PeerAssessmentRepository {
    fun observeOwnAssessments(collegeId: String, courseId: String): Flow<List<PeerAssessment>>
}
