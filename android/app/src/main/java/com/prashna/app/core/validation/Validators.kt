package com.prashna.app.core.validation

import com.prashna.app.core.common.ValidationResult
import com.prashna.app.core.config.AppConfig

/**
 * Pure Kotlin input validators providing immediate UX guidance.
 *
 * SECURITY NOTE: Institutional email verification, domain ownership, duplicate checks,
 * and role permissions are ALWAYS enforced inside trusted Cloud Functions and Firestore rules.
 */
object Validators {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})$")
    private val OTP_REGEX = Regex("^\\d{${AppConfig.OTP_LENGTH}}$")
    private val ID_REGEX = Regex("^[A-Za-z0-9_\\-]{2,60}$")

    fun validateCollegeEmail(rawEmail: String): ValidationResult {
        val email = rawEmail.trim().lowercase()
        if (email.isEmpty()) {
            return ValidationResult.Invalid("Enter your college email address.")
        }
        if (email.length > 160) {
            return ValidationResult.Invalid("Email address must be 160 characters or fewer.")
        }
        val match = EMAIL_REGEX.matchEntire(email)
            ?: return ValidationResult.Invalid("Enter a valid email address (for example, name@college.edu).")

        val domain = match.groupValues[1]
        val matchesHint = AppConfig.domainHints.any { suffix ->
            domain.endsWith(suffix) || domain == suffix.removePrefix(".")
        }
        return if (matchesHint) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Use an approved college domain (${AppConfig.domainHints.joinToString(", ")}). Final check runs on the server.")
        }
    }

    fun validateVerificationCode(rawCode: String): ValidationResult {
        val code = rawCode.trim()
        return if (OTP_REGEX.matches(code)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Enter the ${AppConfig.OTP_LENGTH}-digit verification code sent to your inbox.")
        }
    }

    fun validateDisplayName(rawName: String): ValidationResult {
        val name = rawName.trim()
        return when {
            name.length < AppConfig.MIN_NAME_LENGTH -> ValidationResult.Invalid("Name must be at least ${AppConfig.MIN_NAME_LENGTH} characters.")
            name.length > AppConfig.MAX_NAME_LENGTH -> ValidationResult.Invalid("Name must be ${AppConfig.MAX_NAME_LENGTH} characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateDepartment(rawDepartment: String): ValidationResult {
        val dept = rawDepartment.trim()
        return when {
            dept.isEmpty() -> ValidationResult.Invalid("Select or enter your academic department.")
            dept.length > AppConfig.MAX_DEPARTMENT_LENGTH -> ValidationResult.Invalid("Department must be ${AppConfig.MAX_DEPARTMENT_LENGTH} characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateBio(rawBio: String): ValidationResult {
        return if (rawBio.trim().length > 300) {
            ValidationResult.Invalid("Bio must be 300 characters or fewer.")
        } else {
            ValidationResult.Valid
        }
    }

    fun validateDesignation(rawDesignation: String): ValidationResult {
        val text = rawDesignation.trim()
        return when {
            text.length < 2 -> ValidationResult.Invalid("Enter your faculty designation (for example, Assistant Professor).")
            text.length > 80 -> ValidationResult.Invalid("Designation must be 80 characters or fewer.")
            else -> ValidationResult.Valid
        }
    }

    fun validateOptionalInstitutionalId(rawId: String): ValidationResult {
        val id = rawId.trim()
        if (id.isEmpty()) return ValidationResult.Valid
        return if (ID_REGEX.matches(id)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Use 2-60 letters, numbers, hyphens, or underscores.")
        }
    }
}
