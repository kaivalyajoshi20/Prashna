package com.prashna.app.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.validation.CommunityValidators
import com.prashna.app.domain.model.AnonymousPersona
import com.prashna.app.domain.model.AnonymousQuestion
import com.prashna.app.domain.model.AttachmentItem
import com.prashna.app.domain.model.CommunityAnswer
import com.prashna.app.domain.model.CommunityNotification
import com.prashna.app.domain.model.CommunityNotificationType
import com.prashna.app.domain.model.DisclosedAuthorResult
import com.prashna.app.domain.model.DisclosureReasonCategory
import com.prashna.app.domain.model.DiscussionComment
import com.prashna.app.domain.model.FeedSortMode
import com.prashna.app.domain.model.NotificationPreferences
import com.prashna.app.domain.model.QuestionDraft
import com.prashna.app.domain.model.QuestionFeedFilter
import com.prashna.app.domain.model.QuestionFeedPage
import com.prashna.app.domain.model.ReportCategory
import com.prashna.app.domain.model.ReportTargetType
import com.prashna.app.domain.repository.AnswerCommentRepository
import com.prashna.app.domain.repository.AttachmentStorageRepository
import com.prashna.app.domain.repository.CommunityNotificationRepository
import com.prashna.app.domain.repository.CommunityQuestionRepository
import com.prashna.app.domain.repository.EngagementRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseCommunityQuestionRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : CommunityQuestionRepository {

    override suspend fun getMyAnonymousPersona(collegeId: String): AppResult<AnonymousPersona> = runCatching {
        val result = functions
            .getHttpsCallable("getMyAnonymousIdentity")
            .call(mapOf("collegeId" to collegeId))
            .await()
        @Suppress("UNCHECKED_CAST")
        val data = result.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(
            AnonymousPersona(
                alias = data["alias"] as? String ?: "Campus Scholar",
                handle = data["handle"] as? String ?: "campus-scholar",
                badgeColor = data["badgeColor"] as? String ?: "INDIGO",
            ),
        )
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to load anonymous identity.", it) }

    override suspend fun fetchQuestionFeed(
        collegeId: String,
        filter: QuestionFeedFilter,
        pageSize: Int,
        cursorEpochMs: Long?,
    ): AppResult<QuestionFeedPage> = runCatching {
        var query: Query = firestore.collection("questions")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("status", "PUBLISHED")

        filter.subject?.takeIf { it.isNotBlank() }?.let {
            query = query.whereEqualTo("subject", it)
        }
        filter.departmentId?.takeIf { it.isNotBlank() }?.let {
            query = query.whereEqualTo("departmentId", it)
        }
        if (filter.unansweredOnly || filter.sortMode == FeedSortMode.UNANSWERED) {
            query = query.whereEqualTo("answerCount", 0)
        }

        val searchToken = filter.searchQuery
            .trim()
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .firstOrNull { it.length >= 2 }
        if (searchToken != null) {
            query = query.whereArrayContains("searchTokens", searchToken)
        }

        query = when (filter.sortMode) {
            FeedSortMode.TRENDING -> query.orderBy("trendingScore", Query.Direction.DESCENDING)
                .orderBy("createdAt", Query.Direction.DESCENDING)
            FeedSortMode.MOST_HELPFUL -> query.orderBy("helpfulCount", Query.Direction.DESCENDING)
                .orderBy("createdAt", Query.Direction.DESCENDING)
            FeedSortMode.LATEST, FeedSortMode.UNANSWERED -> query.orderBy("createdAt", Query.Direction.DESCENDING)
        }

        if (cursorEpochMs != null && cursorEpochMs > 0L) {
            query = query.startAfter(Timestamp(cursorEpochMs / 1000L, ((cursorEpochMs % 1000L) * 1_000_000).toInt()))
        }

        val snap = query.limit((pageSize + 1).toLong()).get().await()
        val hasMore = snap.documents.size > pageSize
        val pageDocs = snap.documents.take(pageSize)
        val uid = auth.currentUser?.uid
        val ownIds = loadOwnAuthoredIds(uid, "QUESTION")
        val bookmarkIds = loadBookmarkedIds(uid, collegeId)
        val votedIds = loadVotedIds(uid, "QUESTION")

        val items = pageDocs.mapNotNull { doc ->
            doc.toAnonymousQuestion(
                isOwnPost = doc.id in ownIds,
                isBookmarked = doc.id in bookmarkIds,
                isUpvotedByMe = doc.id in votedIds,
            )
        }
        val nextCursor = items.lastOrNull()?.createdAtEpochMs
        AppResult.Success(QuestionFeedPage(items = items, nextCursorEpochMs = nextCursor, hasMore = hasMore))
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to load question feed.", it) }

    override suspend fun fetchQuestionDetail(collegeId: String, questionId: String): AppResult<AnonymousQuestion> = runCatching {
        val doc = firestore.collection("questions").document(questionId).get().await()
        if (!doc.exists() || doc.getString("collegeId") != collegeId || doc.getString("status") != "PUBLISHED") {
            return AppResult.Error("Question is unavailable or outside your college.")
        }
        val uid = auth.currentUser?.uid
        val own = uid != null && firestore.collection("users").document(uid)
            .collection("authored_items").document("question_$questionId").get().await().exists()
        val bookmarked = uid != null && firestore.collection("bookmarks")
            .document("${uid}_$questionId").get().await().exists()
        val upvoted = uid != null && firestore.collection("votes")
            .document("${uid}_QUESTION_$questionId").get().await().exists()

        val q = doc.toAnonymousQuestion(isOwnPost = own, isBookmarked = bookmarked, isUpvotedByMe = upvoted)
            ?: return AppResult.Error("Question data could not be parsed.")
        AppResult.Success(q)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to load question.", it) }

    override suspend fun publishQuestion(
        collegeId: String,
        departmentId: String,
        subject: String,
        title: String,
        body: String,
        tags: List<String>,
        attachments: List<AttachmentItem>,
        draftId: String?,
    ): AppResult<String> = runCatching {
        val payload = hashMapOf<String, Any?>(
            "collegeId" to collegeId,
            "departmentId" to departmentId,
            "subject" to subject.trim(),
            "title" to title.trim(),
            "body" to body.trim(),
            "tags" to tags,
            "attachments" to attachments.map { it.toMap() },
            "draftId" to draftId,
        )
        val result = functions.getHttpsCallable("publishQuestion").call(payload).await()
        @Suppress("UNCHECKED_CAST")
        val data = result.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["questionId"] as? String ?: "")
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to publish question.", it) }

    override suspend fun updateQuestion(
        questionId: String,
        subject: String,
        title: String,
        body: String,
        tags: List<String>,
    ): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("updateQuestion").call(
            mapOf(
                "questionId" to questionId,
                "subject" to subject.trim(),
                "title" to title.trim(),
                "body" to body.trim(),
                "tags" to tags,
            ),
        ).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to update question.", it) }

    override suspend fun deleteQuestion(questionId: String): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("deleteQuestion").call(mapOf("questionId" to questionId)).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to delete question.", it) }

    override suspend fun saveDraft(draft: QuestionDraft): AppResult<String> = runCatching {
        val id = draft.draftId.ifBlank { UUID.randomUUID().toString() }
        firestore.collection("question_drafts").document(id).set(
            mapOf(
                "draftId" to id,
                "ownerUid" to draft.ownerUid,
                "collegeId" to draft.collegeId,
                "departmentId" to draft.departmentId,
                "subject" to draft.subject,
                "title" to draft.title,
                "body" to draft.body,
                "tags" to draft.tags,
                "attachments" to draft.attachments.map { it.toMap() },
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        AppResult.Success(id)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to save draft.", it) }

    override fun observeMyDrafts(uid: String): Flow<List<QuestionDraft>> = callbackFlow {
        val reg = firestore.collection("question_drafts")
            .whereEqualTo("ownerUid", uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap.documents.map { doc ->
                    QuestionDraft(
                        draftId = doc.id,
                        ownerUid = doc.getString("ownerUid").orEmpty(),
                        collegeId = doc.getString("collegeId").orEmpty(),
                        departmentId = doc.getString("departmentId").orEmpty(),
                        subject = doc.getString("subject").orEmpty(),
                        title = doc.getString("title").orEmpty(),
                        body = doc.getString("body").orEmpty(),
                        tags = (doc.get("tags") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                        attachments = doc.parseAttachments(),
                        updatedAtEpochMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
                    )
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun deleteDraft(draftId: String): AppResult<Unit> = runCatching {
        firestore.collection("question_drafts").document(draftId).delete().await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to delete draft.", it) }

    override suspend fun recordView(questionId: String): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("recordQuestionView").call(mapOf("questionId" to questionId)).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error("View count skipped.") }

    override suspend fun discloseAuthorForFaculty(
        targetType: ReportTargetType,
        targetId: String,
        reasonCategory: DisclosureReasonCategory,
        justification: String,
    ): AppResult<DisclosedAuthorResult> = runCatching {
        val result = functions.getHttpsCallable("discloseQuestionAuthor").call(
            mapOf(
                "targetType" to targetType.name,
                "targetId" to targetId,
                "reasonCategory" to reasonCategory.name,
                "justification" to justification.trim(),
            ),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = result.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(
            DisclosedAuthorResult(
                auditLogId = data["auditLogId"] as? String ?: "",
                targetType = targetType,
                targetId = targetId,
                anonymousAlias = data["anonymousAlias"] as? String ?: "",
                authorFullName = data["authorFullName"] as? String ?: "Unknown",
                authorCollegeEmail = data["authorCollegeEmail"] as? String ?: "",
                authorDepartment = data["authorDepartment"] as? String ?: "",
                authorAcademicYear = data["authorAcademicYear"] as? String ?: "",
            ),
        )
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Identity disclosure denied.", it) }

    private suspend fun loadOwnAuthoredIds(uid: String?, targetType: String): Set<String> {
        if (uid.isNullOrBlank()) return emptySet()
        return runCatching {
            firestore.collection("users").document(uid)
                .collection("authored_items")
                .whereEqualTo("targetType", targetType)
                .get().await()
                .documents.mapNotNull { it.getString("targetId") }.toSet()
        }.getOrDefault(emptySet())
    }

    private suspend fun loadBookmarkedIds(uid: String?, collegeId: String): Set<String> {
        if (uid.isNullOrBlank()) return emptySet()
        return runCatching {
            firestore.collection("bookmarks")
                .whereEqualTo("uid", uid)
                .whereEqualTo("collegeId", collegeId)
                .get().await()
                .documents.mapNotNull { it.getString("questionId") }.toSet()
        }.getOrDefault(emptySet())
    }

    private suspend fun loadVotedIds(uid: String?, targetType: String): Set<String> {
        if (uid.isNullOrBlank()) return emptySet()
        return runCatching {
            firestore.collection("votes")
                .whereEqualTo("uid", uid)
                .whereEqualTo("targetType", targetType)
                .get().await()
                .documents.mapNotNull { it.getString("targetId") }.toSet()
        }.getOrDefault(emptySet())
    }
}

@Singleton
class FirebaseAnswerCommentRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : AnswerCommentRepository {

    override fun observeAnswers(collegeId: String, questionId: String): Flow<List<CommunityAnswer>> = callbackFlow {
        val uid = auth.currentUser?.uid
        var ownIds = emptySet<String>()
        var latestDocs: List<DocumentSnapshot> = emptyList()

        fun emitMerged() {
            val list = latestDocs.map { doc ->
                CommunityAnswer(
                    answerId = doc.id,
                    questionId = doc.getString("questionId").orEmpty(),
                    collegeId = doc.getString("collegeId").orEmpty(),
                    body = doc.getString("body").orEmpty(),
                    attachments = doc.parseAttachments(),
                    anonymousAlias = doc.getString("anonymousAlias") ?: "Campus Scholar",
                    anonymousHandle = doc.getString("anonymousHandle").orEmpty(),
                    anonymousBadgeColor = doc.getString("anonymousBadgeColor") ?: "INDIGO",
                    upvoteCount = (doc.getLong("upvoteCount") ?: 0L).toInt(),
                    isHelpful = doc.getBoolean("isHelpful") ?: false,
                    isAccepted = doc.getBoolean("isAccepted") ?: false,
                    isOwnPost = doc.id in ownIds,
                    createdAtEpochMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    updatedAtEpochMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
                )
            }
            trySend(list)
        }

        val ownReg = if (!uid.isNullOrBlank()) {
            firestore.collection("users").document(uid)
                .collection("authored_items")
                .whereEqualTo("targetType", "ANSWER")
                .addSnapshotListener { snap, _ ->
                    ownIds = snap?.documents?.mapNotNull { it.getString("targetId") }?.toSet() ?: emptySet()
                    emitMerged()
                }
        } else null

        val reg = firestore.collection("answers")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("questionId", questionId)
            .whereEqualTo("status", "PUBLISHED")
            .orderBy("isAccepted", Query.Direction.DESCENDING)
            .orderBy("upvoteCount", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                latestDocs = snap.documents
                emitMerged()
            }
        awaitClose {
            reg.remove()
            ownReg?.remove()
        }
    }

    override suspend fun postAnswer(
        questionId: String,
        body: String,
        attachments: List<AttachmentItem>,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("postAnswer").call(
            mapOf("questionId" to questionId, "body" to body.trim(), "attachments" to attachments.map { it.toMap() }),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["answerId"] as? String ?: "")
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to post answer.", it) }

    override suspend fun updateAnswer(answerId: String, body: String): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("updateAnswer").call(mapOf("answerId" to answerId, "body" to body.trim())).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to update answer.", it) }

    override suspend fun deleteAnswer(answerId: String): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("deleteAnswer").call(mapOf("answerId" to answerId)).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to delete answer.", it) }

    override suspend fun markAnswerStatus(answerId: String, accept: Boolean): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("markAnswerStatus").call(
            mapOf("answerId" to answerId, "action" to if (accept) "ACCEPTED" else "HELPFUL"),
        ).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to update answer status.", it) }

    override fun observeComments(collegeId: String, questionId: String): Flow<List<DiscussionComment>> = callbackFlow {
        val uid = auth.currentUser?.uid
        var ownIds = emptySet<String>()
        var latestDocs: List<DocumentSnapshot> = emptyList()

        fun emitMerged() {
            val list = latestDocs.map { doc ->
                DiscussionComment(
                    commentId = doc.id,
                    questionId = doc.getString("questionId").orEmpty(),
                    collegeId = doc.getString("collegeId").orEmpty(),
                    parentCommentId = doc.getString("parentCommentId"),
                    body = doc.getString("body").orEmpty(),
                    anonymousAlias = doc.getString("anonymousAlias") ?: "Campus Peer",
                    anonymousHandle = doc.getString("anonymousHandle").orEmpty(),
                    isOwnPost = doc.id in ownIds,
                    createdAtEpochMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    updatedAtEpochMs = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
                )
            }
            trySend(list)
        }

        val ownReg = if (!uid.isNullOrBlank()) {
            firestore.collection("users").document(uid)
                .collection("authored_items")
                .whereEqualTo("targetType", "COMMENT")
                .addSnapshotListener { snap, _ ->
                    ownIds = snap?.documents?.mapNotNull { it.getString("targetId") }?.toSet() ?: emptySet()
                    emitMerged()
                }
        } else null

        val reg = firestore.collection("comments")
            .whereEqualTo("collegeId", collegeId)
            .whereEqualTo("questionId", questionId)
            .whereEqualTo("status", "PUBLISHED")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                latestDocs = snap.documents
                emitMerged()
            }
        awaitClose {
            reg.remove()
            ownReg?.remove()
        }
    }

    override suspend fun postComment(
        questionId: String,
        body: String,
        parentCommentId: String?,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("postComment").call(
            mapOf("questionId" to questionId, "body" to body.trim(), "parentCommentId" to parentCommentId),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["commentId"] as? String ?: "")
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to post comment.", it) }

    override suspend fun updateComment(commentId: String, body: String): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("updateComment").call(mapOf("commentId" to commentId, "body" to body.trim())).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to edit comment.", it) }

    override suspend fun deleteComment(commentId: String): AppResult<Unit> = runCatching {
        functions.getHttpsCallable("deleteComment").call(mapOf("commentId" to commentId)).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to delete comment.", it) }
}

@Singleton
class FirebaseEngagementRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : EngagementRepository {

    override suspend fun toggleVote(targetType: String, targetId: String): AppResult<Boolean> = runCatching {
        val res = functions.getHttpsCallable("toggleVote").call(
            mapOf("targetType" to targetType, "targetId" to targetId),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["voted"] as? Boolean ?: false)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to record vote.", it) }

    override suspend fun toggleBookmark(
        uid: String,
        collegeId: String,
        questionId: String,
        currentlyBookmarked: Boolean,
    ): AppResult<Boolean> = runCatching {
        val id = "${uid}_$questionId"
        val ref = firestore.collection("bookmarks").document(id)
        if (currentlyBookmarked) {
            ref.delete().await()
            AppResult.Success(false)
        } else {
            ref.set(
                mapOf(
                    "bookmarkId" to id,
                    "uid" to uid,
                    "collegeId" to collegeId,
                    "questionId" to questionId,
                    "createdAt" to Timestamp.now(),
                ),
            ).await()
            AppResult.Success(true)
        }
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to update bookmark.", it) }

    override fun observeBookmarkedIds(uid: String, collegeId: String): Flow<Set<String>> = callbackFlow {
        val reg = firestore.collection("bookmarks")
            .whereEqualTo("uid", uid)
            .whereEqualTo("collegeId", collegeId)
            .addSnapshotListener { snap, _ ->
                trySend(snap?.documents?.mapNotNull { it.getString("questionId") }?.toSet() ?: emptySet())
            }
        awaitClose { reg.remove() }
    }

    override suspend fun submitReport(
        collegeId: String,
        targetType: ReportTargetType,
        targetId: String,
        category: ReportCategory,
        details: String,
    ): AppResult<String> = runCatching {
        val res = functions.getHttpsCallable("submitContentReport").call(
            mapOf(
                "collegeId" to collegeId,
                "targetType" to targetType.name,
                "targetId" to targetId,
                "category" to category.name,
                "details" to details.trim(),
            ),
        ).await()
        @Suppress("UNCHECKED_CAST")
        val data = res.getData() as? Map<String, Any?> ?: emptyMap()
        AppResult.Success(data["reportId"] as? String ?: "")
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to submit report.", it) }
}

@Singleton
class FirebaseCommunityNotificationRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
) : CommunityNotificationRepository {

    override fun observeNotifications(uid: String): Flow<List<CommunityNotification>> = callbackFlow {
        val reg = firestore.collection("notifications")
            .whereEqualTo("recipientUid", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { doc ->
                    val typeName = doc.getString("type") ?: "ACADEMIC_DISCUSSION"
                    CommunityNotification(
                        notificationId = doc.id,
                        recipientUid = doc.getString("recipientUid").orEmpty(),
                        collegeId = doc.getString("collegeId").orEmpty(),
                        type = runCatching { CommunityNotificationType.valueOf(typeName) }
                            .getOrDefault(CommunityNotificationType.ACADEMIC_DISCUSSION),
                        title = doc.getString("title").orEmpty(),
                        body = doc.getString("body").orEmpty(),
                        questionId = doc.getString("questionId").orEmpty(),
                        isRead = doc.getBoolean("isRead") ?: false,
                        createdAtEpochMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun markRead(notificationId: String): AppResult<Unit> = runCatching {
        firestore.collection("notifications").document(notificationId).update("isRead", true).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to mark notification read.", it) }

    override fun observePreferences(uid: String): Flow<NotificationPreferences> = callbackFlow {
        val reg = firestore.collection("user_notification_preferences").document(uid)
            .addSnapshotListener { snap, _ ->
                trySend(
                    NotificationPreferences(
                        uid = uid,
                        newAnswers = snap?.getBoolean("newAnswers") ?: true,
                        commentReplies = snap?.getBoolean("commentReplies") ?: true,
                        helpfulMarks = snap?.getBoolean("helpfulMarks") ?: true,
                        acceptedAnswers = snap?.getBoolean("acceptedAnswers") ?: true,
                        discussionUpdates = snap?.getBoolean("discussionUpdates") ?: true,
                    ),
                )
            }
        awaitClose { reg.remove() }
    }

    override suspend fun savePreferences(prefs: NotificationPreferences): AppResult<Unit> = runCatching {
        firestore.collection("user_notification_preferences").document(prefs.uid).set(
            mapOf(
                "uid" to prefs.uid,
                "newAnswers" to prefs.newAnswers,
                "commentReplies" to prefs.commentReplies,
                "helpfulMarks" to prefs.helpfulMarks,
                "acceptedAnswers" to prefs.acceptedAnswers,
                "discussionUpdates" to prefs.discussionUpdates,
                "updatedAt" to Timestamp.now(),
            ),
        ).await()
        AppResult.Success(Unit)
    }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to save preferences.", it) }
}

@Singleton
class FirebaseAttachmentStorageRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val storage: FirebaseStorage,
) : AttachmentStorageRepository {

    override suspend fun uploadCommunityAttachment(
        collegeId: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
    ): AppResult<AttachmentItem> {
        val validation = CommunityValidators.validateAttachment(fileName, mimeType, bytes.size.toLong(), 0)
        if (validation != null) return AppResult.Error(validation)

        return runCatching {
            val uid = auth.currentUser?.uid ?: error("Sign in required.")
            val opaqueId = UUID.randomUUID().toString()
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            val path = "qa-attachments/$collegeId/$opaqueId/$safeName"
            val uploaderHash = MessageDigest.getInstance("SHA-256")
                .digest("$collegeId:$uid".toByteArray())
                .joinToString("") { "%02x".format(it) }
                .take(24)

            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .setCustomMetadata("collegeId", collegeId)
                .setCustomMetadata("uploaderHash", uploaderHash)
                .build()

            val ref = storage.reference.child(path)
            ref.putBytes(bytes, metadata).await()
            val url = ref.downloadUrl.await().toString()
            AppResult.Success(
                AttachmentItem(
                    attachmentId = opaqueId,
                    fileName = safeName,
                    mimeType = mimeType,
                    sizeBytes = bytes.size.toLong(),
                    storagePath = path,
                    downloadUrl = url,
                ),
            )
        }.getOrElse { AppResult.Error(it.localizedMessage ?: "Unable to upload attachment.", it) }
    }
}

private fun AttachmentItem.toMap(): Map<String, Any> = mapOf(
    "attachmentId" to attachmentId,
    "fileName" to fileName,
    "mimeType" to mimeType,
    "sizeBytes" to sizeBytes,
    "storagePath" to storagePath,
    "downloadUrl" to downloadUrl,
)

private fun DocumentSnapshot.parseAttachments(): List<AttachmentItem> {
    val raw = get("attachments") as? List<*> ?: return emptyList()
    return raw.mapNotNull { entry ->
        val map = entry as? Map<*, *> ?: return@mapNotNull null
        AttachmentItem(
            attachmentId = map["attachmentId"] as? String ?: "",
            fileName = map["fileName"] as? String ?: "file",
            mimeType = map["mimeType"] as? String ?: "application/octet-stream",
            sizeBytes = (map["sizeBytes"] as? Number)?.toLong() ?: 0L,
            storagePath = map["storagePath"] as? String ?: "",
            downloadUrl = map["downloadUrl"] as? String ?: "",
        )
    }
}

private fun DocumentSnapshot.toAnonymousQuestion(
    isOwnPost: Boolean,
    isBookmarked: Boolean,
    isUpvotedByMe: Boolean,
): AnonymousQuestion = AnonymousQuestion(
    questionId = id,
    collegeId = getString("collegeId").orEmpty(),
    departmentId = getString("departmentId").orEmpty(),
    departmentName = getString("departmentName").orEmpty(),
    subject = getString("subject").orEmpty(),
    title = getString("title").orEmpty(),
    body = getString("body").orEmpty(),
    tags = (get("tags") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
    attachments = parseAttachments(),
    anonymousAlias = getString("anonymousAlias") ?: "Campus Scholar",
    anonymousHandle = getString("anonymousHandle").orEmpty(),
    anonymousBadgeColor = getString("anonymousBadgeColor") ?: "INDIGO",
    answerCount = (getLong("answerCount") ?: 0L).toInt(),
    commentCount = (getLong("commentCount") ?: 0L).toInt(),
    helpfulCount = (getLong("helpfulCount") ?: 0L).toInt(),
    upvoteCount = (getLong("upvoteCount") ?: 0L).toInt(),
    viewCount = (getLong("viewCount") ?: 0L).toInt(),
    hasAcceptedAnswer = getBoolean("hasAcceptedAnswer") ?: false,
    isBookmarked = isBookmarked,
    isUpvotedByMe = isUpvotedByMe,
    isOwnPost = isOwnPost,
    createdAtEpochMs = getTimestamp("createdAt")?.toDate()?.time ?: 0L,
    updatedAtEpochMs = getTimestamp("updatedAt")?.toDate()?.time ?: 0L,
)
