package com.prashna.app.core.validation

/**
 * Client-side validation mirroring authoritative Part 4 Cloud Functions checks.
 */
object ProjectValidators {
    const val MIN_PROJECT_TITLE = 5
    const val MAX_PROJECT_TITLE = 160
    const val MIN_PROJECT_DESC = 15
    const val MAX_PROJECT_DESC = 4000
    const val MAX_EVIDENCE_BYTES = 25L * 1024L * 1024L
    const val MAX_EVIDENCE_FILES = 8
    const val DEFAULT_MIN_PEER_EVALS = 3

    val ALLOWED_EVIDENCE_MIMES = setOf(
        "application/pdf",
        "image/png",
        "image/jpeg",
        "image/webp",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    )

    private val SAFE_NAME = Regex("^[a-zA-Z0-9._\\-]{1,128}$")

    fun validateProject(title: String, description: String, subject: String, departmentId: String): String? {
        if (title.trim().length < MIN_PROJECT_TITLE) return "Project title must be at least $MIN_PROJECT_TITLE characters."
        if (title.trim().length > MAX_PROJECT_TITLE) return "Project title cannot exceed $MAX_PROJECT_TITLE characters."
        if (description.trim().length < MIN_PROJECT_DESC) return "Add at least $MIN_PROJECT_DESC characters describing the project."
        if (description.trim().length > MAX_PROJECT_DESC) return "Description cannot exceed $MAX_PROJECT_DESC characters."
        if (subject.isBlank() || departmentId.isBlank()) return "Select both a subject and a department."
        return null
    }

    fun validateHttpsUrl(raw: String, label: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("https://") && !trimmed.contains(" ")) null
        else "$label must start with https://"
    }

    fun validateEvidenceFile(fileName: String, mimeType: String, sizeBytes: Long, currentCount: Int): String? {
        if (currentCount >= MAX_EVIDENCE_FILES) return "Maximum $MAX_EVIDENCE_FILES evidence files per version."
        if (!SAFE_NAME.matches(fileName) || fileName.contains("..")) return "Filename contains unsafe characters."
        if (mimeType.lowercase() !in ALLOWED_EVIDENCE_MIMES) return "Unsupported file format."
        if (sizeBytes <= 0L || sizeBytes > MAX_EVIDENCE_BYTES) return "File must be 25 MB or smaller."
        return null
    }

    fun validatePeerEvaluation(scores: Map<String, Int>, feedback: String): String? {
        if (scores.isEmpty()) return "Score every evaluation criterion."
        if (scores.values.any { it !in 1..5 }) return "Scores must be between 1 and 5."
        if (feedback.trim().length < 10) return "Provide constructive feedback (at least 10 characters)."
        return null
    }

    fun validateFacultyDecision(decision: String, feedback: String): String? {
        if ((decision == "REJECTED" || decision == "ADDITIONAL_EVIDENCE_REQUIRED") && feedback.trim().length < 10) {
            return "Provide at least 10 characters of feedback for rejections or evidence requests."
        }
        return null
    }

    fun defaultCriteriaWeights(): Map<String, Int> = linkedMapOf(
        "originality" to 15,
        "technical" to 20,
        "problemSolving" to 15,
        "creativity" to 10,
        "usefulness" to 15,
        "documentation" to 10,
        "presentation" to 10,
        "contribution" to 5,
    )
}
