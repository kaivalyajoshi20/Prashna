package com.prashna.app.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.prashna.app.core.common.AppError
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.network.NetworkMonitor
import com.prashna.app.domain.model.AcademicYear
import com.prashna.app.domain.model.AccountType
import com.prashna.app.domain.model.AuthSignInOutcome
import com.prashna.app.domain.model.FacultyApprovalRecord
import com.prashna.app.domain.model.FacultyApprovalStatus
import com.prashna.app.domain.model.InstitutionalDomain
import com.prashna.app.domain.model.UserPrivatePii
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.model.VerificationRequest
import com.prashna.app.domain.model.VerificationStatus
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.NotificationRepository
import com.prashna.app.domain.repository.UserRepository
import com.prashna.app.domain.repository.VerificationRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
) : AuthRepository {

    override val currentUserId: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.uid)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser?.uid)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override fun isSignedIn(): Boolean = auth.currentUser != null

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<AuthSignInOutcome> {
        if (!networkMonitor.isOnline.value) {
            return AppResult.Failure(AppError.NetworkUnavailable())
        }
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: return AppResult.Failure(AppError.Unauthenticated())
            val isNewUser = result.additionalUserInfo?.isNewUser == true

            val profileRef = firestore.collection("users").document(user.uid)
            val privateRef = profileRef.collection("private").document("info")
            val existingSnapshot = profileRef.get().await()

            if (!existingSnapshot.exists()) {
                val safeName = (user.displayName ?: "Campus Member").take(80)
                val bootstrapProfile = mapOf(
                    "uid" to user.uid,
                    "fullName" to safeName,
                    "photoUrl" to (user.photoUrl?.toString()?.take(512) ?: ""),
                    "bio" to "",
                    "collegeId" to "",
                    "collegeName" to "",
                    "departmentId" to "",
                    "department" to "",
                    "courseId" to "",
                    "courseName" to "",
                    "academicYear" to AcademicYear.UNSPECIFIED.name,
                    "accountType" to AccountType.UNASSIGNED.name,
                    "verificationStatus" to VerificationStatus.UNVERIFIED.name,
                    "facultyApprovalStatus" to FacultyApprovalStatus.NONE.name,
                    "facultyApproved" to false,
                    "onboardingCompleted" to false,
                    "profileCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                profileRef.set(bootstrapProfile, SetOptions.merge()).await()

                val bootstrapPii = mapOf(
                    "uid" to user.uid,
                    "googleEmail" to (user.email ?: "").lowercase(),
                    "collegeEmail" to "",
                    "collegeEmailVerified" to false,
                    "institutionalDomain" to "",
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                privateRef.set(bootstrapPii, SetOptions.merge()).await()
            } else {
                privateRef.update(
                    mapOf(
                        "lastLoginAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }

            val updatedSnapshot = profileRef.get().await()
            AppResult.Success(
                AuthSignInOutcome(
                    profile = updatedSnapshot.toUserProfile(user.uid),
                    isNewUser = isNewUser || !existingSnapshot.exists(),
                ),
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = t.localizedMessage ?: "Google Sign-In failed."))
        }
    }

    override suspend fun signOut(): AppResult<Unit> = try {
        auth.signOut()
        AppResult.Success(Unit)
    } catch (t: Throwable) {
        AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to sign out right now."))
    }
}

@Singleton
class FirebaseUserRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
) : UserRepository {

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val registration = firestore.collection("users")
            .document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) trySend(null)
                else trySend(snapshot.toUserProfile(uid))
            }
        awaitClose { registration.remove() }
    }

    override fun observePrivatePii(uid: String): Flow<UserPrivatePii?> = callbackFlow {
        val registration = firestore.collection("users")
            .document(uid)
            .collection("private")
            .document("info")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    trySend(null)
                } else {
                    trySend(
                        UserPrivatePii(
                            uid = uid,
                            googleEmail = snapshot.getString("googleEmail").orEmpty(),
                            collegeEmail = snapshot.getString("collegeEmail").orEmpty(),
                            emailVerified = snapshot.getBoolean("collegeEmailVerified") ?: false,
                            institutionalDomain = snapshot.getString("institutionalDomain").orEmpty(),
                            rollOrEmployeeId = snapshot.getString("rollOrEmployeeId").orEmpty(),
                            fcmToken = snapshot.getString("fcmToken"),
                        ),
                    )
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun updateProfileBasics(
        uid: String,
        displayName: String,
        bio: String,
        photoUrl: String?,
        markProfileCompleted: Boolean,
    ): AppResult<Unit> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        return try {
            val updates = mutableMapOf<String, Any>(
                "fullName" to displayName.trim().take(80),
                "bio" to bio.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (photoUrl != null) updates["photoUrl"] = photoUrl.take(512)
            if (markProfileCompleted) updates["profileCompleted"] = true

            firestore.collection("users").document(uid).update(updates).await()
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to save profile updates."))
        }
    }

    override suspend fun syncFcmToken(uid: String, token: String): AppResult<Unit> = try {
        firestore.collection("users")
            .document(uid)
            .collection("private")
            .document("info")
            .update(
                mapOf(
                    "fcmToken" to token.take(512),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        AppResult.Success(Unit)
    } catch (t: Throwable) {
        AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to register notification token."))
    }
}

@Singleton
class FirebaseVerificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
    private val auth: FirebaseAuth,
    private val networkMonitor: NetworkMonitor,
) : VerificationRepository {

    override fun observeVerificationRequest(uid: String): Flow<VerificationRequest?> = callbackFlow {
        val reg = firestore.collection("verification_requests")
            .document(uid)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(null)
                } else {
                    val statusRaw = snap.getString("status") ?: VerificationStatus.PENDING.name
                    trySend(
                        VerificationRequest(
                            requestId = snap.id,
                            uid = snap.getString("uid") ?: uid,
                            collegeId = snap.getString("collegeId").orEmpty(),
                            collegeEmail = snap.getString("collegeEmail").orEmpty(),
                            domain = snap.getString("domain").orEmpty(),
                            status = VerificationStatus.entries.firstOrNull { it.name == statusRaw }
                                ?: VerificationStatus.PENDING,
                            attemptsRemaining = (snap.getLong("attemptsRemaining") ?: 0L).toInt(),
                            expiresAtEpochMs = snap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L,
                            resendAvailableAtEpochMs = snap.getTimestamp("resendAvailableAt")?.toDate()?.time ?: 0L,
                        ),
                    )
                }
            }
        awaitClose { reg.remove() }
    }

    override fun observeFacultyApproval(uid: String, collegeId: String): Flow<FacultyApprovalRecord?> = callbackFlow {
        val approvalId = "${uid}_${collegeId}"
        val reg = firestore.collection("faculty_approvals")
            .document(approvalId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    trySend(null)
                } else {
                    val raw = snap.getString("status") ?: FacultyApprovalStatus.NONE.name
                    trySend(
                        FacultyApprovalRecord(
                            approvalId = snap.id,
                            uid = snap.getString("uid") ?: uid,
                            collegeId = snap.getString("collegeId") ?: collegeId,
                            departmentId = snap.getString("departmentId").orEmpty(),
                            designation = snap.getString("designation").orEmpty(),
                            employeeId = snap.getString("employeeId").orEmpty(),
                            status = FacultyApprovalStatus.entries.firstOrNull { it.name == raw }
                                ?: FacultyApprovalStatus.NONE,
                            reviewNotes = snap.getString("reviewNotes").orEmpty(),
                        ),
                    )
                }
            }
        awaitClose { reg.remove() }
    }

    override suspend fun fetchApprovedDomains(): AppResult<List<InstitutionalDomain>> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        return try {
            val snap = firestore.collection("college_domains").whereEqualTo("active", true).get().await()
            AppResult.Success(
                snap.documents.mapNotNull { doc ->
                    val domain = doc.getString("domain") ?: return@mapNotNull null
                    InstitutionalDomain(
                        domain = domain,
                        collegeId = doc.getString("collegeId").orEmpty(),
                        institutionName = doc.getString("institutionName") ?: domain,
                        requiresFacultyAllowlist = doc.getBoolean("requiresFacultyAllowlist") ?: true,
                        active = true,
                    )
                },
            )
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to load approved college domains."))
        }
    }

    override suspend fun requestCollegeEmailVerification(collegeEmail: String): AppResult<String> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        return try {
            val result = functions
                .getHttpsCallable("requestCollegeVerification")
                .call(mapOf("collegeEmail" to collegeEmail.trim().lowercase()))
                .await()
            @Suppress("UNCHECKED_CAST")
            val data = result.data as? Map<String, Any?>
            AppResult.Success(data?.get("message") as? String ?: "Verification code sent to your college inbox.")
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = t.localizedMessage ?: "Unable to send verification code."))
        }
    }

    override suspend fun confirmCollegeEmailCode(collegeEmail: String, code: String): AppResult<UserProfile> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        val uid = auth.currentUser?.uid ?: return AppResult.Failure(AppError.Unauthenticated())
        return try {
            functions
                .getHttpsCallable("confirmCollegeVerification")
                .call(mapOf("collegeEmail" to collegeEmail.trim().lowercase(), "code" to code.trim()))
                .await()
            val updated = firestore.collection("users").document(uid).get().await()
            AppResult.Success(updated.toUserProfile(uid))
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = t.localizedMessage ?: "Invalid or expired verification code."))
        }
    }

    override suspend fun completeStudentOnboarding(
        fullName: String,
        departmentId: String,
        courseId: String,
        academicYear: AcademicYear,
        rollNumber: String,
    ): AppResult<UserProfile> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        val uid = auth.currentUser?.uid ?: return AppResult.Failure(AppError.Unauthenticated())
        return try {
            functions
                .getHttpsCallable("completeStudentOnboarding")
                .call(
                    mapOf(
                        "fullName" to fullName.trim().take(80),
                        "departmentId" to departmentId,
                        "courseId" to courseId,
                        "academicYear" to academicYear.name,
                        "rollNumber" to rollNumber.trim().take(60),
                    ),
                ).await()
            val updated = firestore.collection("users").document(uid).get().await()
            AppResult.Success(updated.toUserProfile(uid))
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = t.localizedMessage ?: "Student onboarding failed."))
        }
    }

    override suspend fun submitFacultyOnboarding(
        fullName: String,
        departmentId: String,
        designation: String,
        employeeId: String,
        credentialStoragePath: String,
    ): AppResult<UserProfile> {
        if (!networkMonitor.isOnline.value) return AppResult.Failure(AppError.NetworkUnavailable())
        val uid = auth.currentUser?.uid ?: return AppResult.Failure(AppError.Unauthenticated())
        return try {
            functions
                .getHttpsCallable("submitFacultyOnboarding")
                .call(
                    mapOf(
                        "fullName" to fullName.trim().take(80),
                        "departmentId" to departmentId,
                        "designation" to designation.trim().take(80),
                        "employeeId" to employeeId.trim().take(60),
                        "credentialStoragePath" to credentialStoragePath.take(320),
                    ),
                ).await()
            val updated = firestore.collection("users").document(uid).get().await()
            AppResult.Success(updated.toUserProfile(uid))
        } catch (t: Throwable) {
            AppResult.Failure(AppError.Unknown(cause = t, userMessage = t.localizedMessage ?: "Faculty onboarding request failed."))
        }
    }
}

@Singleton
class FirebaseNotificationRepository @Inject constructor(
    private val messaging: FirebaseMessaging,
) : NotificationRepository {
    override suspend fun fetchCurrentToken(): AppResult<String> = try {
        AppResult.Success(messaging.token.await())
    } catch (t: Throwable) {
        AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to retrieve push notification token."))
    }

    override suspend fun subscribeCampusTopic(topic: String): AppResult<Unit> = try {
        messaging.subscribeToTopic(topic).await()
        AppResult.Success(Unit)
    } catch (t: Throwable) {
        AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to subscribe to notifications."))
    }

    override suspend fun unsubscribeCampusTopic(topic: String): AppResult<Unit> = try {
        messaging.unsubscribeFromTopic(topic).await()
        AppResult.Success(Unit)
    } catch (t: Throwable) {
        AppResult.Failure(AppError.Unknown(cause = t, userMessage = "Unable to unsubscribe from notifications."))
    }
}

internal fun DocumentSnapshot.toUserProfile(fallbackUid: String): UserProfile {
    val rawType = getString("accountType") ?: AccountType.UNASSIGNED.name
    val rawStatus = getString("verificationStatus") ?: VerificationStatus.UNVERIFIED.name
    val rawApproval = getString("facultyApprovalStatus") ?: FacultyApprovalStatus.NONE.name
    val rawYear = getString("academicYear") ?: AcademicYear.UNSPECIFIED.name
    return UserProfile(
        uid = getString("uid") ?: fallbackUid,
        displayName = getString("fullName") ?: getString("displayName") ?: "Campus Member",
        photoUrl = getString("photoUrl")?.takeIf { it.isNotBlank() },
        bio = getString("bio").orEmpty(),
        collegeId = getString("collegeId").orEmpty(),
        collegeName = getString("collegeName").orEmpty(),
        departmentId = getString("departmentId").orEmpty(),
        department = getString("department").orEmpty(),
        courseId = getString("courseId").orEmpty(),
        courseName = getString("courseName").orEmpty(),
        academicYear = AcademicYear.entries.firstOrNull { it.name == rawYear } ?: AcademicYear.UNSPECIFIED,
        accountType = AccountType.entries.firstOrNull { it.name == rawType } ?: AccountType.UNASSIGNED,
        verificationStatus = VerificationStatus.entries.firstOrNull { it.name == rawStatus }
            ?: VerificationStatus.UNVERIFIED,
        facultyApprovalStatus = FacultyApprovalStatus.entries.firstOrNull { it.name == rawApproval }
            ?: FacultyApprovalStatus.NONE,
        facultyApproved = getBoolean("facultyApproved") ?: false,
        onboardingCompleted = getBoolean("onboardingCompleted") ?: false,
        profileCompleted = getBoolean("profileCompleted") ?: false,
    )
}
