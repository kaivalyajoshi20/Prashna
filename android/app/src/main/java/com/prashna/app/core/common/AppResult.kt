package com.prashna.app.core.common

/**
 * Explicit outcome wrapper for repository and use-case calls.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

sealed interface AppError {
    val userMessage: String

    data class NetworkUnavailable(
        override val userMessage: String = "No internet connection. Reconnect and try again.",
    ) : AppError

    data class Unauthenticated(
        override val userMessage: String = "Your session has expired. Please sign in again.",
    ) : AppError

    data class PermissionDenied(
        override val userMessage: String = "You do not have permission to perform this action.",
    ) : AppError

    data class InvalidDomain(
        override val userMessage: String = "This email domain is not approved for PRASHNA verification.",
    ) : AppError

    data class ConfigurationMissing(
        override val userMessage: String = "Firebase configuration is not yet attached to this build.",
    ) : AppError

    data class Validation(
        override val userMessage: String,
    ) : AppError

    data class Cancelled(
        override val userMessage: String = "Sign-in was cancelled.",
    ) : AppError

    data class Unknown(
        override val userMessage: String = "Something went wrong. Please try again.",
        val cause: Throwable? = null,
    ) : AppError
}

/**
 * Generic async UI state for Compose screens.
 */
sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val recoverable: Boolean = true) : UiState<Nothing>
}

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult

    val isValid: Boolean get() = this is Valid
    val errorOrNull: String? get() = (this as? Invalid)?.message
}
