package com.prashna.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storageMetadata
import com.prashna.app.core.common.AppError
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.network.NetworkMonitor
import com.prashna.app.domain.model.AcademicYear
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.College
import com.prashna.app.domain.model.CollegeMembership
import com.prashna.app.domain.model.Course
import com.prashna.app.domain.model.Department
import com.prashna.app.domain.model.MembershipStatus
import com.prashna.app.domain.repository.CollegeEcosystemRepository
import com.prashna.app.domain.repository.ProfileStorageRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseCollegeEcosystemRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
) : CollegeEcosystemRepository {

    override suspend fun fetchActiveColleges(): AppResult<List<College>> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        return try {
            val snap = firestore.collection("colleges").whereEqualTo("active", true).get().await()
            AppResult.Success(
                snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    College(
                        collegeId = doc.id,
                        code = doc.getString("code").orEmpty(),
                        name = name,
                        city = doc.getString("city").orEmpty(),
                        state = doc.getString("state").orEmpty(),
                        requiresFacultyApproval = doc.getBoolean("requiresFacultyApproval") ?: true,
                        active = true,
                    )
                }.sortedBy { it.name },
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to load colleges."))
        }
    }

    override suspend fun fetchDepartmentsForCollege(collegeId: String): AppResult<List<Department>> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        return try {
            val snap = firestore.collection("departments")
                .whereEqualTo("collegeId", collegeId)
                .whereEqualTo("active", true)
                .get()
                .await()
            AppResult.Success(
                snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    Department(
                        departmentId = doc.id,
                        collegeId = doc.getString("collegeId") ?: collegeId,
                        code = doc.getString("code").orEmpty(),
                        name = name,
                        active = true,
                    )
                }.sortedBy { it.name },
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.PermissionDenied("You are only authorized to access departments in your verified college."))
        }
    }

    override suspend fun fetchCoursesForDepartment(
        collegeId: String,
        departmentId: String,
    ): AppResult<List<Course>> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        return try {
            val snap = firestore.collection("courses")
                .whereEqualTo("collegeId", collegeId)
                .whereEqualTo("departmentId", departmentId)
                .whereEqualTo("active", true)
                .get()
                .await()
            AppResult.Success(
                snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    Course(
                        courseId = doc.id,
                        collegeId = doc.getString("collegeId") ?: collegeId,
                        departmentId = doc.getString("departmentId") ?: departmentId,
                        code = doc.getString("code").orEmpty(),
                        name = name,
                        durationYears = (doc.getLong("durationYears") ?: 4L).toInt(),
                        active = true,
                    )
                }.sortedBy { it.name },
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.PermissionDenied("Cross-college course access is not permitted."))
        }
    }

    override fun observeUserMembership(uid: String, collegeId: String): Flow<CollegeMembership?> = callbackFlow {
        val membershipId = "${uid}_${collegeId}"
        val reg = firestore.collection("memberships")
            .document(membershipId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(null)
                } else {
                    val roleRaw = snap.getString("role") ?: AccountType.STUDENT.name
                    val statusRaw = snap.getString("status") ?: MembershipStatus.PENDING_APPROVAL.name
                    val yearRaw = snap.getString("academicYear") ?: AcademicYear.UNSPECIFIED.name
                    trySend(
                        CollegeMembership(
                            membershipId = snap.id,
                            uid = snap.getString("uid") ?: uid,
                            collegeId = snap.getString("collegeId") ?: collegeId,
                            departmentId = snap.getString("departmentId").orEmpty(),
                            courseId = snap.getString("courseId").orEmpty(),
                            academicYear = AcademicYear.entries.firstOrNull { it.name == yearRaw }
                                ?: AcademicYear.UNSPECIFIED,
                            role = AccountType.entries.firstOrNull { it.name == roleRaw } ?: AccountType.STUDENT,
                            status = MembershipStatus.entries.firstOrNull { it.name == statusRaw }
                                ?: MembershipStatus.PENDING_APPROVAL,
                        ),
                    )
                }
            }
        awaitClose { reg.remove() }
    }
}

@Singleton
class FirebaseProfileStorageRepository @Inject constructor(
    private val storage: FirebaseStorage,
    private val networkMonitor: NetworkMonitor,
) : ProfileStorageRepository {

    override suspend fun uploadAvatar(uid: String, bytes: ByteArray, mimeType: String): AppResult<String> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        if (bytes.size > 5 * 1024 * 1024) {
            return AppResult.Failure(AppError.Validation("Profile photo must be 5 MB or smaller."))
        }
        if (mimeType !in listOf("image/jpeg", "image/png", "image/webp")) {
            return AppResult.Failure(AppError.Validation("Upload a JPEG, PNG, or WebP image."))
        }
        return try {
            val ext = mimeType.substringAfter('/')
            val ref = storage.reference.child("avatars/$uid/profile_${UUID.randomUUID()}.$ext")
            ref.putBytes(bytes, storageMetadata { contentType = mimeType }).await()
            val url = ref.downloadUrl.await().toString()
            AppResult.Success(url)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to upload profile photo."))
        }
    }

    override suspend fun uploadFacultyCredential(
        collegeId: String,
        uid: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
    ): AppResult<String> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        if (bytes.size > 10 * 1024 * 1024) {
            return AppResult.Failure(AppError.Validation("Credential proof must be 10 MB or smaller."))
        }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
        val path = "faculty-credentials/$collegeId/$uid/${UUID.randomUUID()}_$safeName"
        return try {
            storage.reference.child(path).putBytes(bytes, storageMetadata { contentType = mimeType }).await()
            AppResult.Success(path)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to upload faculty credential proof."))
        }
    }
}
