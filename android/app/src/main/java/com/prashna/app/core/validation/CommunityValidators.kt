package com.prashna.app.core.validation

import com.prashna.app.domain.model.AttachmentItem

/**
 * Client-side UX validators matching authoritative server-side Cloud Function checks.
 */
object CommunityValidators {
    const val MIN_TITLE_LEN = 10
    const val MAX_TITLE_LEN = 180
    const val MIN_BODY_LEN = 20
    const val MAX_BODY_LEN = 6000
    const val MIN_ANSWER_LEN = 15
    const val MIN_COMMENT_LEN = 2
    const val MAX_COMMENT_LEN = 1200
    const val MAX_TAGS = 6
    const val MAX_ATTACHMENTS = 5
    const val MAX_ATTACHMENT_BYTES = 15L * 1024L * 1024L
    const val MIN_JUSTIFICATION_LEN = 15
    const val MAX_JUSTIFICATION_LEN = 500

    val ALLOWED_MIME_TYPES = setOf(
        "application/pdf",
        "image/png",
        "image/jpeg",
        "image/webp",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    )

    private val SAFE_FILENAME = Regex("^[a-zA-Z0-9._\\-]{1,128}$")
    private val BLOCKED_TERMS = listOf("kill yourself", "doxx", "spamlink", "free crypto")

    fun validateQuestionTitle(title: String): String? {
        val trimmed = title.trim()
        if (trimmed.length < MIN_TITLE_LEN) return "Title must be at least $MIN_TITLE_LEN characters."
        if (trimmed.length > MAX_TITLE_LEN) return "Title cannot exceed $MAX_TITLE_LEN characters."
        if (containsBlockedTerm(trimmed)) return "Title contains disallowed content."
        return null
    }

    fun validateQuestionBody(body: String): String? {
        val trimmed = body.trim()
        if (trimmed.length < MIN_BODY_LEN) return "Add at least $MIN_BODY_LEN characters describing your doubt."
        if (trimmed.length > MAX_BODY_LEN) return "Description cannot exceed $MAX_BODY_LEN characters."
        if (containsBlockedTerm(trimmed)) return "Description contains disallowed content."
        return null
    }

    fun validateAnswerBody(body: String): String? {
        val trimmed = body.trim()
        if (trimmed.length < MIN_ANSWER_LEN) return "Answer must be at least $MIN_ANSWER_LEN characters."
        if (trimmed.length > MAX_BODY_LEN) return "Answer cannot exceed $MAX_BODY_LEN characters."
        if (containsBlockedTerm(trimmed)) return "Answer contains disallowed content."
        return null
    }

    fun validateCommentBody(body: String): String? {
        val trimmed = body.trim()
        if (trimmed.length < MIN_COMMENT_LEN) return "Comment is too short."
        if (trimmed.length > MAX_COMMENT_LEN) return "Comment cannot exceed $MAX_COMMENT_LEN characters."
        if (containsBlockedTerm(trimmed)) return "Comment contains disallowed content."
        return null
    }

    fun parseTags(rawInput: String): List<String> = rawInput
        .split(",")
        .map { it.trim().lowercase().replace(Regex("[^a-z0-9\\-]"), "") }
        .filter { it.length in 2..24 }
        .distinct()
        .take(MAX_TAGS)

    fun validateAttachment(fileName: String, mimeType: String, sizeBytes: Long, currentCount: Int): String? {
        if (currentCount >= MAX_ATTACHMENTS) return "Maximum $MAX_ATTACHMENTS attachments allowed."
        if (!SAFE_FILENAME.matches(fileName) || fileName.contains("..")) return "Filename contains unsafe characters."
        if (mimeType.lowercase() !in ALLOWED_MIME_TYPES) return "Only PDF, PNG, JPEG, WEBP, DOCX, XLSX, or PPTX files are allowed."
        if (sizeBytes <= 0L || sizeBytes > MAX_ATTACHMENT_BYTES) return "File must be 15 MB or smaller."
        return null
    }

    fun validateDisclosureJustification(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.length < MIN_JUSTIFICATION_LEN) {
            return "Enter a clear academic/safety reason (at least $MIN_JUSTIFICATION_LEN characters)."
        }
        if (trimmed.length > MAX_JUSTIFICATION_LEN) {
            return "Justification cannot exceed $MAX_JUSTIFICATION_LEN characters."
        }
        return null
    }

    fun sanitizeAttachmentList(list: List<AttachmentItem>): List<AttachmentItem> =
        list.take(MAX_ATTACHMENTS).filter { it.mimeType.lowercase() in ALLOWED_MIME_TYPES }

    private fun containsBlockedTerm(value: String): Boolean {
        val lower = value.lowercase()
        return BLOCKED_TERMS.any { lower.contains(it) }
    }
}
