package com.prashna.app.domain.repository

import com.prashna.app.core.common.AppResult
import com.prashna.app.domain.model.AnonymousPersona
import com.prashna.app.domain.model.AnonymousQuestion
import com.prashna.app.domain.model.AttachmentItem
import com.prashna.app.domain.model.CommunityAnswer
import com.prashna.app.domain.model.CommunityNotification
import com.prashna.app.domain.model.DisclosedAuthorResult
import com.prashna.app.domain.model.DisclosureReasonCategory
import com.prashna.app.domain.model.DiscussionComment
import com.prashna.app.domain.model.NotificationPreferences
import com.prashna.app.domain.model.QuestionDraft
import com.prashna.app.domain.model.QuestionFeedFilter
import com.prashna.app.domain.model.QuestionFeedPage
import com.prashna.app.domain.model.ReportCategory
import com.prashna.app.domain.model.ReportTargetType
import kotlinx.coroutines.flow.Flow

interface CommunityQuestionRepository {
    suspend fun getMyAnonymousPersona(collegeId: String): AppResult<AnonymousPersona>
    suspend fun fetchQuestionFeed(
        collegeId: String,
        filter: QuestionFeedFilter,
        pageSize: Int = 15,
        cursorEpochMs: Long? = null,
    ): AppResult<QuestionFeedPage>
    suspend fun fetchQuestionDetail(collegeId: String, questionId: String): AppResult<AnonymousQuestion>
    suspend fun publishQuestion(
        collegeId: String,
        departmentId: String,
        subject: String,
        title: String,
        body: String,
        tags: List<String>,
        attachments: List<AttachmentItem>,
        draftId: String? = null,
    ): AppResult<String>
    suspend fun updateQuestion(
        questionId: String,
        subject: String,
        title: String,
        body: String,
        tags: List<String>,
    ): AppResult<Unit>
    suspend fun deleteQuestion(questionId: String): AppResult<Unit>
    suspend fun saveDraft(draft: QuestionDraft): AppResult<String>
    fun observeMyDrafts(uid: String): Flow<List<QuestionDraft>>
    suspend fun deleteDraft(draftId: String): AppResult<Unit>
    suspend fun recordView(questionId: String): AppResult<Unit>
    suspend fun discloseAuthorForFaculty(
        targetType: ReportTargetType,
        targetId: String,
        reasonCategory: DisclosureReasonCategory,
        justification: String,
    ): AppResult<DisclosedAuthorResult>
}

interface AnswerCommentRepository {
    fun observeAnswers(collegeId: String, questionId: String): Flow<List<CommunityAnswer>>
    suspend fun postAnswer(
        questionId: String,
        body: String,
        attachments: List<AttachmentItem>,
    ): AppResult<String>
    suspend fun updateAnswer(answerId: String, body: String): AppResult<Unit>
    suspend fun deleteAnswer(answerId: String): AppResult<Unit>
    suspend fun markAnswerStatus(answerId: String, accept: Boolean): AppResult<Unit>

    fun observeComments(collegeId: String, questionId: String): Flow<List<DiscussionComment>>
    suspend fun postComment(
        questionId: String,
        body: String,
        parentCommentId: String? = null,
    ): AppResult<String>
    suspend fun updateComment(commentId: String, body: String): AppResult<Unit>
    suspend fun deleteComment(commentId: String): AppResult<Unit>
}

interface EngagementRepository {
    suspend fun toggleVote(targetType: String, targetId: String): AppResult<Boolean>
    suspend fun toggleBookmark(uid: String, collegeId: String, questionId: String, currentlyBookmarked: Boolean): AppResult<Boolean>
    fun observeBookmarkedIds(uid: String, collegeId: String): Flow<Set<String>>
    suspend fun submitReport(
        collegeId: String,
        targetType: ReportTargetType,
        targetId: String,
        category: ReportCategory,
        details: String,
    ): AppResult<String>
}

interface CommunityNotificationRepository {
    fun observeNotifications(uid: String): Flow<List<CommunityNotification>>
    suspend fun markRead(notificationId: String): AppResult<Unit>
    fun observePreferences(uid: String): Flow<NotificationPreferences>
    suspend fun savePreferences(prefs: NotificationPreferences): AppResult<Unit>
}

interface AttachmentStorageRepository {
    suspend fun uploadCommunityAttachment(
        collegeId: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
    ): AppResult<AttachmentItem>
}
