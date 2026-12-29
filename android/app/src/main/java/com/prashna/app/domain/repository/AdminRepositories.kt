package com.prashna.app.domain.repository

import com.prashna.app.core.common.AppResult
import com.prashna.app.domain.model.AccountStatus
import com.prashna.app.domain.model.GlobalSearchResultItem
import com.prashna.app.domain.model.ModerationActionRecord
import com.prashna.app.domain.model.ModerationDecision
import com.prashna.app.domain.model.PlatformSettingsRecord
import com.prashna.app.domain.model.SecurityAuditLogRecord
import kotlinx.coroutines.flow.Flow

interface PlatformAdminRepository {
    fun observeModerationHistory(): Flow<List<ModerationActionRecord>>
    fun observeSecurityAuditLogs(): Flow<List<SecurityAuditLogRecord>>
    fun observePlatformSettings(): Flow<PlatformSettingsRecord>
    suspend fun isCurrentUserSuperAdmin(): Boolean
    suspend fun upsertCollege(collegeId: String, code: String, name: String, city: String, active: Boolean): AppResult<String>
    suspend fun upsertApprovedDomain(domain: String, collegeId: String, institutionName: String, active: Boolean): AppResult<String>
    suspend fun upsertDepartmentOrCourse(
        kind: String,
        collegeId: String,
        departmentId: String,
        code: String,
        name: String,
        durationYears: Int,
        active: Boolean,
    ): AppResult<String>
    suspend fun setUserAccountStatus(targetUid: String, status: AccountStatus, reason: String): AppResult<Unit>
    suspend fun moderateReport(reportId: String, decision: ModerationDecision, reason: String): AppResult<String>
    suspend fun reviewFacultyRequest(approvalId: String, approved: Boolean, reviewNotes: String): AppResult<Unit>
    suspend fun updatePlatformSettings(settings: PlatformSettingsRecord): AppResult<Unit>
}

interface GlobalSearchRepository {
    suspend fun searchCampus(query: String, scope: String, limit: Int = 20): AppResult<List<GlobalSearchResultItem>>
}
