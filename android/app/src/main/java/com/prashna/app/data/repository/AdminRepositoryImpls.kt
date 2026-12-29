package com.prashna.app.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.prashna.app.core.common.AppResult
import com.prashna.app.domain.model.AccountStatus
import com.prashna.app.domain.model.GlobalSearchResultItem
import com.prashna.app.domain.model.ModerationActionRecord
import com.prashna.app.domain.model.ModerationDecision
import com.prashna.app.domain.model.PlatformSettingsRecord
import com.prashna.app.domain.model.SecurityAuditLogRecord
import com.prashna.app.domain.repository.GlobalSearchRepository
import com.prashna.app.domain.repository.PlatformAdminRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebasePlatformAdminRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : PlatformAdminRepository {

    override fun observeModerationHistory(): Flow<List<ModerationActionRecord>> = callbackFlow {
        val reg = firestore.collection("moderation_actions")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().map { d ->
                    ModerationActionRecord(
                        actionId = d.id,
                        reportId = d.getString("reportId").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        targetType = d.getString("targetType").orEmpty(),
                        targetId = d.getString("targetId").orEmpty(),
                        decision = d.getString("decision").orEmpty(),
                        reason = d.getString("reason").orEmpty(),
                        moderatorUid = d.getString("moderatorUid").orEmpty(),
                        createdAtEpochMs = d.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    )
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeSecurityAuditLogs(): Flow<List<SecurityAuditLogRecord>> = callbackFlow {
        val reg = firestore.collection("security_audit_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().map { d ->
                    SecurityAuditLogRecord(
                        logId = d.id,
                        eventType = d.getString("eventType").orEmpty(),
                        actorUid = d.getString("actorUid").orEmpty(),
                        outcome = d.getString("outcome").orEmpty(),
                        collegeId = d.getString("collegeId").orEmpty(),
                        targetId = d.getString("targetId").orEmpty(),
                        summary = d.getString("summary").orEmpty(),
                        createdAtEpochMs = d.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    )
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observePlatformSettings(): Flow<PlatformSettingsRecord> = callbackFlow {
        val reg = firestore.collection("platform_settings").document("global")
            .addSnapshotListener { d, _ ->
                trySend(
                    PlatformSettingsRecord(
                        maintenanceMode = d?.getBoolean("maintenanceMode") ?: false,
                        activeSemesterLabel = d?.getString("activeSemesterLabel").orEmpty().ifBlank { "Semester 2026-27 Odd" },
                        defaultMinPeerEvaluations = (d?.getLong("defaultMinPeerEvaluations") ?: 3L).toInt(),
                        maxEvidenceUploadMb = (d?.getLong("maxEvidenceUploadMb") ?: 25L).toInt(),
                    ),
                )
            }
        awaitClose { reg.remove() }
    }

    override suspend fun isCurrentUserSuperAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return runCatching {
            val token = user.getIdToken(false).await()
            if (token.claims["platformAdmin"] == true) return@runCatching true
            val adminDoc = firestore.collection("admins").document(user.uid).get().await()
            adminDoc.exists() && adminDoc.getBoolean("active") != false
        }.getOrDefault(false)
    }

    override suspend fun upsertCollege(
        collegeId: String,
        code: String,
        name: String,
        city: String,
        active: Boolean,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("upsertCollege")
            .call(mapOf("collegeId" to collegeId, "code" to code, "name" to name, "city" to city, "active" to active))
            .await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?>
        AppResult.Success(data?.get("collegeId")?.toString().orEmpty())
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Failed to update college.", it) }

    override suspend fun upsertApprovedDomain(
        domain: String,
        collegeId: String,
        institutionName: String,
        active: Boolean,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("upsertCollegeDomain")
            .call(mapOf("domain" to domain, "collegeId" to collegeId, "institutionName" to institutionName, "active" to active))
            .await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?>
        AppResult.Success(data?.get("domain")?.toString().orEmpty())
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Failed to update approved domain.", it) }

    override suspend fun upsertDepartmentOrCourse(
        kind: String,
        collegeId: String,
        departmentId: String,
        code: String,
        name: String,
        durationYears: Int,
        active: Boolean,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("upsertDepartmentOrCourse")
            .call(
                mapOf(
                    "kind" to kind,
                    "collegeId" to collegeId,
                    "departmentId" to departmentId,
                    "code" to code,
                    "name" to name,
                    "durationYears" to durationYears,
                    "active" to active,
                ),
            )
            .await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?>
        AppResult.Success(data?.get("id")?.toString().orEmpty())
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Failed to save academic unit.", it) }

    override suspend fun setUserAccountStatus(
        targetUid: String,
        status: AccountStatus,
        reason: String,
    ): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("setUserAccountStatus")
            .call(mapOf("targetUid" to targetUid, "status" to status.name, "reason" to reason))
            .await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Failed to update account status.", it) }

    override suspend fun moderateReport(
        reportId: String,
        decision: ModerationDecision,
        reason: String,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("moderateReportedContent")
            .call(mapOf("reportId" to reportId, "decision" to decision.name, "reason" to reason))
            .await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?>
        AppResult.Success(data?.get("actionId")?.toString().orEmpty())
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Failed to apply moderation decision.", it) }

    override suspend fun reviewFacultyRequest(
        approvalId: String,
        approved: Boolean,
        reviewNotes: String,
    ): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("reviewFacultyApproval")
            .call(
                mapOf(
                    "approvalId" to approvalId,
                    "decision" to if (approved) "APPROVED" else "REJECTED",
                    "reviewNotes" to reviewNotes,
                ),
            )
            .await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Failed to review faculty approval.", it) }

    override suspend fun updatePlatformSettings(settings: PlatformSettingsRecord): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("updatePlatformSettings")
            .call(
                mapOf(
                    "maintenanceMode" to settings.maintenanceMode,
                    "activeSemesterLabel" to settings.activeSemesterLabel,
                    "defaultMinPeerEvaluations" to settings.defaultMinPeerEvaluations,
                    "maxEvidenceUploadMb" to settings.maxEvidenceUploadMb,
                ),
            )
            .await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Failed to save platform settings.", it) }
}

@Singleton
class FirebaseGlobalSearchRepository @Inject constructor(
    private val functions: FirebaseFunctions,
) : GlobalSearchRepository {

    override suspend fun searchCampus(
        query: String,
        scope: String,
        limit: Int,
    ): AppResult<List<GlobalSearchResultItem>> = runCatching {
        val res = functions.getHttpsCallable("globalCampusSearch")
            .call(mapOf("query" to query, "scope" to scope, "limit" to limit))
            .await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val rawItems = data?.get("items") as? List<Map<String, Any?>> ?: emptyList()
        val mapped = rawItems.map { item ->
            GlobalSearchResultItem(
                id = item["id"]?.toString().orEmpty(),
                type = item["type"]?.toString().orEmpty(),
                title = item["title"]?.toString().orEmpty(),
                subtitle = item["subtitle"]?.toString().orEmpty(),
                route = item["route"]?.toString().orEmpty(),
            )
        }
        AppResult.Success(mapped)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Search failed.", it) }
}
