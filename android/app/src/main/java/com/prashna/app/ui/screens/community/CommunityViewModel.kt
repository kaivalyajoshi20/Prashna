package com.prashna.app.ui.screens.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prashna.app.core.common.AppResult
import com.prashna.app.core.validation.CommunityValidators
import com.prashna.app.domain.model.AnonymousPersona
import com.prashna.app.domain.model.AnonymousQuestion
import com.prashna.app.domain.model.AttachmentItem
import com.prashna.app.domain.model.CommunityAnswer
import com.prashna.app.domain.model.CommunityNotification
import com.prashna.app.domain.model.Department
import com.prashna.app.domain.model.DisclosedAuthorResult
import com.prashna.app.domain.model.DisclosureReasonCategory
import com.prashna.app.domain.model.DiscussionComment
import com.prashna.app.domain.model.FeedSortMode
import com.prashna.app.domain.model.NotificationPreferences
import com.prashna.app.domain.model.QuestionDraft
import com.prashna.app.domain.model.QuestionFeedFilter
import com.prashna.app.domain.model.ReportCategory
import com.prashna.app.domain.model.ReportTargetType
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.repository.AnswerCommentRepository
import com.prashna.app.domain.repository.AttachmentStorageRepository
import com.prashna.app.domain.repository.AuthRepository
import com.prashna.app.domain.repository.CollegeEcosystemRepository
import com.prashna.app.domain.repository.CommunityNotificationRepository
import com.prashna.app.domain.repository.CommunityQuestionRepository
import com.prashna.app.domain.repository.EngagementRepository
import com.prashna.app.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CommunityUiState(
    val profile: UserProfile? = null,
    val myPersona: AnonymousPersona? = null,
    val departments: List<Department> = emptyList(),
    val filter: QuestionFeedFilter = QuestionFeedFilter(),
    val questions: List<AnonymousQuestion> = emptyList(),
    val bookmarkedIds: Set<String> = emptySet(),
    val drafts: List<QuestionDraft> = emptyList(),
    val activeQuestion: AnonymousQuestion? = null,
    val answers: List<CommunityAnswer> = emptyList(),
    val comments: List<DiscussionComment> = emptyList(),
    val notifications: List<CommunityNotification> = emptyList(),
    val preferences: NotificationPreferences? = null,
    val disclosedAuthor: DisclosedAuthorResult? = null,
    val isLoadingFeed: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val nextCursorEpochMs: Long? = null,
    val isSubmitting: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    val reportTarget: Pair<ReportTargetType, String>? = null,
)

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val ecosystemRepository: CollegeEcosystemRepository,
    private val questionRepository: CommunityQuestionRepository,
    private val answerCommentRepository: AnswerCommentRepository,
    private val engagementRepository: EngagementRepository,
    private val notificationRepository: CommunityNotificationRepository,
    private val storageRepository: AttachmentStorageRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CommunityUiState())
    val uiState: StateFlow<CommunityUiState> = _uiState.asStateFlow()

    private val collegeId: String get() = _uiState.value.profile?.collegeId.orEmpty()
    private val currentUid: String get() = _uiState.value.profile?.uid.orEmpty()

    init {
        bootstrap()
    }

    fun bootstrap() {
        viewModelScope.launch {
            val uid = authRepository.currentUserId.firstOrNull() ?: return@launch
            val profile = userRepository.observeUserProfile(uid).firstOrNull() ?: return@launch
            _uiState.update { it.copy(profile = profile) }

            if (profile.collegeId.isBlank()) return@launch
            val personaRes = questionRepository.getMyAnonymousPersona(profile.collegeId)
            val deptsRes = ecosystemRepository.fetchDepartmentsForCollege(profile.collegeId)

            _uiState.update {
                it.copy(
                    myPersona = (personaRes as? AppResult.Success)?.data,
                    departments = (deptsRes as? AppResult.Success)?.data ?: emptyList(),
                )
            }

            launch {
                engagementRepository.observeBookmarkedIds(uid, profile.collegeId).collect { ids ->
                    _uiState.update { state ->
                        state.copy(
                            bookmarkedIds = ids,
                            questions = state.questions.map { q -> q.copy(isBookmarked = q.questionId in ids) },
                            activeQuestion = state.activeQuestion?.let { aq -> aq.copy(isBookmarked = aq.questionId in ids) },
                        )
                    }
                }
            }
            launch {
                questionRepository.observeMyDrafts(uid).collect { list ->
                    _uiState.update { it.copy(drafts = list) }
                }
            }
            launch {
                notificationRepository.observeNotifications(uid).collect { list ->
                    _uiState.update { it.copy(notifications = list) }
                }
            }
            launch {
                notificationRepository.observePreferences(uid).collect { prefs ->
                    _uiState.update { it.copy(preferences = prefs) }
                }
            }

            loadFeed(reset = true)
        }
    }

    fun applyFilter(transform: (QuestionFeedFilter) -> QuestionFeedFilter) {
        _uiState.update { it.copy(filter = transform(it.filter)) }
        loadFeed(reset = true)
    }

    fun setSortMode(sortMode: FeedSortMode) = applyFilter { it.copy(sortMode = sortMode) }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(filter = it.filter.copy(searchQuery = query)) }
    }

    fun runSearch() = loadFeed(reset = true)

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun loadFeed(reset: Boolean, isPullToRefresh: Boolean = false) {
        val cid = collegeId
        if (cid.isBlank()) return
        viewModelScope.launch {
            if (reset) {
                _uiState.update {
                    it.copy(
                        isLoadingFeed = !isPullToRefresh,
                        isRefreshing = isPullToRefresh,
                        errorMessage = null,
                    )
                }
            } else {
                if (!_uiState.value.hasMore || _uiState.value.isLoadingMore) return@launch
                _uiState.update { it.copy(isLoadingMore = true) }
            }

            val cursor = if (reset) null else _uiState.value.nextCursorEpochMs
            when (val res = questionRepository.fetchQuestionFeed(cid, _uiState.value.filter, cursorEpochMs = cursor)) {
                is AppResult.Success -> {
                    val page = res.data
                    _uiState.update { state ->
                        val merged = if (reset) page.items else (state.questions + page.items).distinctBy { it.questionId }
                        state.copy(
                            questions = merged,
                            hasMore = page.hasMore,
                            nextCursorEpochMs = page.nextCursorEpochMs,
                            isLoadingFeed = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingFeed = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = res.message,
                        )
                    }
                }
                AppResult.Loading -> Unit
            }
        }
    }

    fun openQuestion(questionId: String) {
        val cid = collegeId
        if (cid.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null, disclosedAuthor = null) }
            when (val res = questionRepository.fetchQuestionDetail(cid, questionId)) {
                is AppResult.Success -> _uiState.update { it.copy(activeQuestion = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
            questionRepository.recordView(questionId)
            launch {
                answerCommentRepository.observeAnswers(cid, questionId).collect { list ->
                    _uiState.update { it.copy(answers = list) }
                }
            }
            launch {
                answerCommentRepository.observeComments(cid, questionId).collect { list ->
                    _uiState.update { it.copy(comments = list) }
                }
            }
        }
    }

    fun publishQuestion(
        title: String,
        body: String,
        subject: String,
        departmentId: String,
        rawTags: String,
        attachments: List<AttachmentItem>,
        draftId: String? = null,
        editingQuestionId: String? = null,
        onSuccess: (String) -> Unit,
    ) {
        val titleErr = CommunityValidators.validateQuestionTitle(title)
        val bodyErr = CommunityValidators.validateQuestionBody(body)
        if (titleErr != null || bodyErr != null || subject.isBlank() || departmentId.isBlank()) {
            _uiState.update {
                it.copy(errorMessage = titleErr ?: bodyErr ?: "Select both a subject and department.")
            }
            return
        }
        val tags = CommunityValidators.parseTags(rawTags)
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = if (!editingQuestionId.isNullOrBlank()) {
                when (val upd = questionRepository.updateQuestion(editingQuestionId, subject, title, body, tags)) {
                    is AppResult.Success -> AppResult.Success(editingQuestionId)
                    is AppResult.Error -> upd
                    AppResult.Loading -> AppResult.Loading
                }
            } else {
                questionRepository.publishQuestion(collegeId, departmentId, subject, title, body, tags, attachments, draftId)
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, feedbackMessage = "Question posted anonymously.") }
                    loadFeed(reset = true)
                    onSuccess(result.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun saveDraft(
        draftId: String,
        title: String,
        body: String,
        subject: String,
        departmentId: String,
        rawTags: String,
        attachments: List<AttachmentItem>,
    ) {
        if (currentUid.isBlank() || collegeId.isBlank()) return
        viewModelScope.launch {
            val draft = QuestionDraft(
                draftId = draftId,
                ownerUid = currentUid,
                collegeId = collegeId,
                departmentId = departmentId,
                subject = subject,
                title = title,
                body = body,
                tags = CommunityValidators.parseTags(rawTags),
                attachments = attachments,
            )
            when (val res = questionRepository.saveDraft(draft)) {
                is AppResult.Success -> _uiState.update { it.copy(feedbackMessage = "Saved privately as draft.") }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteQuestion(questionId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val res = questionRepository.deleteQuestion(questionId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(feedbackMessage = "Question removed.") }
                    loadFeed(reset = true)
                    onDeleted()
                }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun submitAnswer(
        questionId: String,
        body: String,
        attachments: List<AttachmentItem>,
        editingAnswerId: String? = null,
        onSuccess: () -> Unit,
    ) {
        val err = CommunityValidators.validateAnswerBody(body)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = if (!editingAnswerId.isNullOrBlank()) {
                answerCommentRepository.updateAnswer(editingAnswerId, body)
            } else {
                when (val post = answerCommentRepository.postAnswer(questionId, body, attachments)) {
                    is AppResult.Success -> AppResult.Success(Unit)
                    is AppResult.Error -> post
                    AppResult.Loading -> AppResult.Loading
                }
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, feedbackMessage = "Answer published anonymously.") }
                    onSuccess()
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = result.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun markAnswerStatus(answerId: String, accept: Boolean) {
        viewModelScope.launch {
            when (val res = answerCommentRepository.markAnswerStatus(answerId, accept)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(feedbackMessage = if (accept) "Answer accepted." else "Marked as helpful.")
                }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun postComment(questionId: String, body: String, parentCommentId: String? = null) {
        val err = CommunityValidators.validateCommentBody(body)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }
        viewModelScope.launch {
            when (val res = answerCommentRepository.postComment(questionId, body, parentCommentId)) {
                is AppResult.Success -> _uiState.update { it.copy(feedbackMessage = "Comment added.") }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            when (val res = answerCommentRepository.deleteComment(commentId)) {
                is AppResult.Success -> _uiState.update { it.copy(feedbackMessage = "Comment removed.") }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun toggleUpvote(targetType: String, targetId: String) {
        viewModelScope.launch {
            when (val res = engagementRepository.toggleVote(targetType, targetId)) {
                is AppResult.Success -> {
                    val voted = res.data
                    _uiState.update { state ->
                        if (targetType == "QUESTION") {
                            val updated = state.questions.map { q ->
                                if (q.questionId == targetId) {
                                    val delta = if (voted == q.isUpvotedByMe) 0 else if (voted) 1 else -1
                                    q.copy(isUpvotedByMe = voted, upvoteCount = (q.upvoteCount + delta).coerceAtLeast(0))
                                } else q
                            }
                            val active = state.activeQuestion?.let { aq ->
                                if (aq.questionId == targetId) {
                                    val delta = if (voted == aq.isUpvotedByMe) 0 else if (voted) 1 else -1
                                    aq.copy(isUpvotedByMe = voted, upvoteCount = (aq.upvoteCount + delta).coerceAtLeast(0))
                                } else aq
                            }
                            state.copy(questions = updated, activeQuestion = active)
                        } else {
                            val updatedAns = state.answers.map { a ->
                                if (a.answerId == targetId) {
                                    val delta = if (voted == a.isUpvotedByMe) 0 else if (voted) 1 else -1
                                    a.copy(isUpvotedByMe = voted, upvoteCount = (a.upvoteCount + delta).coerceAtLeast(0))
                                } else a
                            }
                            state.copy(answers = updatedAns)
                        }
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun toggleBookmark(questionId: String, currentlyBookmarked: Boolean) {
        if (currentUid.isBlank() || collegeId.isBlank()) return
        viewModelScope.launch {
            engagementRepository.toggleBookmark(currentUid, collegeId, questionId, currentlyBookmarked)
        }
    }

    fun prepareReport(targetType: ReportTargetType, targetId: String) {
        _uiState.update { it.copy(reportTarget = targetType to targetId) }
    }

    fun submitReport(category: ReportCategory, details: String, onSubmitted: () -> Unit) {
        val target = _uiState.value.reportTarget ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            when (val res = engagementRepository.submitReport(collegeId, target.first, target.second, category, details)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, reportTarget = null, feedbackMessage = "Report submitted for review.") }
                    onSubmitted()
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun discloseAuthor(
        targetType: ReportTargetType,
        targetId: String,
        category: DisclosureReasonCategory,
        justification: String,
    ) {
        val err = CommunityValidators.validateDisclosureJustification(justification)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = questionRepository.discloseAuthorForFaculty(targetType, targetId, category, justification)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, disclosedAuthor = res.data, feedbackMessage = "Identity disclosure logged (${res.data.auditLogId.take(8)}).")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun uploadAttachment(
        fileName: String,
        bytes: ByteArray,
        mimeType: String,
        onUploaded: (AttachmentItem) -> Unit,
    ) {
        viewModelScope.launch {
            when (val res = storageRepository.uploadCommunityAttachment(collegeId, fileName, bytes, mimeType)) {
                is AppResult.Success -> onUploaded(res.data)
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
                AppResult.Loading -> Unit
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { notificationRepository.markRead(notificationId) }
    }

    fun updateNotificationPrefs(prefs: NotificationPreferences) {
        viewModelScope.launch { notificationRepository.savePreferences(prefs) }
    }
}
