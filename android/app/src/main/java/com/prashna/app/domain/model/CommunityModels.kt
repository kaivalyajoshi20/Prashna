package com.prashna.app.domain.model

/**
 * PRASHNA Part 3 Domain Models — Anonymous Questions & Academic Community.
 *
 * CRITICAL PRIVACY CONTRACT:
 * None of the student-facing models (`AnonymousQuestion`, `CommunityAnswer`, `DiscussionComment`)
 * contain a real `authorUid`, email, or personal metadata. Authorship ownership for Edit/Delete UI
 * is derived strictly from the caller's own `/users/{uid}/authored_items` private index.
 */

enum class FeedSortMode(val label: String) {
    LATEST("Latest"),
    TRENDING("Trending"),
    MOST_HELPFUL("Most Helpful"),
    UNANSWERED("Unanswered"),
}

enum class ReportCategory(val label: String) {
    SPAM("Spam or self-promotion"),
    HARASSMENT("Harassment or bullying"),
    ABUSIVE_CONTENT("Abusive or hateful content"),
    MISINFORMATION("Academic misinformation"),
    PRIVACY_LEAK("Attempts to reveal identity"),
    MALICIOUS_ATTACHMENT("Unsafe or malicious attachment"),
    OTHER("Other policy violation"),
}

enum class ReportTargetType {
    QUESTION,
    ANSWER,
    COMMENT,
}

enum class DisclosureReasonCategory(val label: String) {
    ACADEMIC_INTEGRITY("Academic integrity investigation"),
    SAFETY_CONCERN("Campus safety concern"),
    HARASSMENT_REPORT("Harassment report review"),
    WELLBEING_CHECK("Student wellbeing concern"),
    ADMINISTRATIVE_AUDIT("Authorized administrative audit"),
}

enum class CommunityNotificationType {
    NEW_ANSWER,
    COMMENT_REPLY,
    HELPFUL_ANSWER,
    ACCEPTED_ANSWER,
    ACADEMIC_DISCUSSION,
    MODERATION_ALERT,
}

data class AnonymousPersona(
    val alias: String,
    val handle: String,
    val badgeColor: String,
)

data class AttachmentItem(
    val attachmentId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val storagePath: String,
    val downloadUrl: String = "",
) {
    val isImage: Boolean get() = mimeType.startsWith("image/")
    val readableSize: String
        get() = when {
            sizeBytes >= 1024 * 1024 -> "${"%.1f".format(sizeBytes / (1024.0 * 1024.0))} MB"
            sizeBytes >= 1024 -> "${sizeBytes / 1024} KB"
            else -> "$sizeBytes B"
        }
}

/**
 * Public-safe anonymous question. Intentionally omits `authorUid` and PII.
 */
data class AnonymousQuestion(
    val questionId: String,
    val collegeId: String,
    val departmentId: String,
    val departmentName: String,
    val subject: String,
    val title: String,
    val body: String,
    val tags: List<String> = emptyList(),
    val attachments: List<AttachmentItem> = emptyList(),
    val anonymousAlias: String,
    val anonymousHandle: String,
    val anonymousBadgeColor: String = "INDIGO",
    val answerCount: Int = 0,
    val commentCount: Int = 0,
    val helpfulCount: Int = 0,
    val upvoteCount: Int = 0,
    val viewCount: Int = 0,
    val hasAcceptedAnswer: Boolean = false,
    val isBookmarked: Boolean = false,
    val isUpvotedByMe: Boolean = false,
    val isOwnPost: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

data class QuestionDraft(
    val draftId: String,
    val ownerUid: String,
    val collegeId: String,
    val departmentId: String,
    val subject: String,
    val title: String,
    val body: String,
    val tags: List<String> = emptyList(),
    val attachments: List<AttachmentItem> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
)

/**
 * Public-safe anonymous answer. Intentionally omits `authorUid` and PII.
 */
data class CommunityAnswer(
    val answerId: String,
    val questionId: String,
    val collegeId: String,
    val body: String,
    val attachments: List<AttachmentItem> = emptyList(),
    val anonymousAlias: String,
    val anonymousHandle: String,
    val anonymousBadgeColor: String = "INDIGO",
    val upvoteCount: Int = 0,
    val isHelpful: Boolean = false,
    val isAccepted: Boolean = false,
    val isUpvotedByMe: Boolean = false,
    val isOwnPost: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

/**
 * Threaded anonymous comment or reply. Intentionally omits `authorUid` and PII.
 */
data class DiscussionComment(
    val commentId: String,
    val questionId: String,
    val collegeId: String,
    val parentCommentId: String? = null,
    val body: String,
    val anonymousAlias: String,
    val anonymousHandle: String,
    val isOwnPost: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

data class QuestionFeedFilter(
    val sortMode: FeedSortMode = FeedSortMode.LATEST,
    val subject: String? = null,
    val departmentId: String? = null,
    val unansweredOnly: Boolean = false,
    val searchQuery: String = "",
)

data class QuestionFeedPage(
    val items: List<AnonymousQuestion>,
    val nextCursorEpochMs: Long? = null,
    val hasMore: Boolean = false,
)

data class CommunityNotification(
    val notificationId: String,
    val recipientUid: String,
    val collegeId: String,
    val type: CommunityNotificationType,
    val title: String,
    val body: String,
    val questionId: String,
    val isRead: Boolean,
    val createdAtEpochMs: Long = 0L,
)

data class NotificationPreferences(
    val uid: String,
    val newAnswers: Boolean = true,
    val commentReplies: Boolean = true,
    val helpfulMarks: Boolean = true,
    val acceptedAnswers: Boolean = true,
    val discussionUpdates: Boolean = true,
)

/**
 * Returned ONLY to authorized same-college faculty via audited Cloud Function.
 */
data class DisclosedAuthorResult(
    val auditLogId: String,
    val targetType: ReportTargetType,
    val targetId: String,
    val anonymousAlias: String,
    val authorFullName: String,
    val authorCollegeEmail: String,
    val authorDepartment: String,
    val authorAcademicYear: String,
)
