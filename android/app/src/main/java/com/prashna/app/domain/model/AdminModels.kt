package com.prashna.app.domain.model

/**
 * PRASHNA Part 5 Domain Models — Single Platform-Wide Super Admin, Moderation,
 * Immediate Read-Only Restriction Mode, Security Audit Logs, Global Search & Settings.
 */

enum class AccountStatus(val displayLabel: String) {
    ACTIVE("Active"),
    RESTRICTED_READ_ONLY("Read-Only Restricted"),
    DEACTIVATED("Deactivated"),
}

enum class ModerationDecision(val displayLabel: String) {
    DISMISS("Dismiss Report"),
    WARN("Issue Warning"),
    REMOVE_CONTENT("Remove Content"),
    RESTRICT_READ_ONLY("Restrict Read-Only"),
}

enum class UnifiedNotificationCategory(val label: String) {
    ALL("All"),
    AUTH("Account"),
    COMMUNITY("Q&A"),
    PROJECTS("Projects"),
    MODERATION("Moderation"),
    SECURITY("Security"),
}

data class ModerationActionRecord(
    val actionId: String,
    val reportId: String = "",
    val collegeId: String,
    val targetType: String,
    val targetId: String,
    val decision: String,
    val reason: String,
    val moderatorUid: String,
    val createdAtEpochMs: Long = 0L,
)

data class SecurityAuditLogRecord(
    val logId: String,
    val eventType: String,
    val actorUid: String,
    val outcome: String,
    val collegeId: String,
    val targetId: String = "",
    val summary: String,
    val createdAtEpochMs: Long = 0L,
)

data class PlatformSettingsRecord(
    val maintenanceMode: Boolean = false,
    val activeSemesterLabel: String = "Semester 2026-27 Odd",
    val defaultMinPeerEvaluations: Int = 3,
    val maxEvidenceUploadMb: Int = 25,
)

data class GlobalSearchResultItem(
    val id: String,
    val type: String, // QUESTION | ANSWER | SUBJECT | DEPARTMENT | PROJECT
    val title: String,
    val subtitle: String,
    val route: String,
)

data class AdminOverviewMetrics(
    val totalColleges: Int = 0,
    val pendingFacultyApprovals: Int = 0,
    val openReports: Int = 0,
    val restrictedAccounts: Int = 0,
    val recentAuditEvents: Int = 0,
)
