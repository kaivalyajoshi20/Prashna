package com.prashna.app.core.config

import com.prashna.app.BuildConfig

/**
 * Centralized non-secret application configuration.
 * Secrets and OAuth credentials are never hardcoded in source files.
 */
object AppConfig {
    const val APP_NAME = "PRASHNA"
    const val PACKAGE_NAME = "com.prashna.app"
    const val PART_VERSION = "1.0.0 · Complete (Parts 1–5)"

    val appEnv: String get() = BuildConfig.APP_ENV
    val googleWebClientId: String get() = BuildConfig.GOOGLE_WEB_CLIENT_ID
    val firebaseDatabaseId: String get() = BuildConfig.FIREBASE_DATABASE_ID
    val cloudFunctionsRegion: String get() = BuildConfig.CLOUD_FUNCTIONS_REGION

    // Safe public integration points for legal documentation (override via institution portal)
    const val PRIVACY_POLICY_URL = "https://prashna-campus.example.edu/privacy"
    const val TERMS_CONDITIONS_URL = "https://prashna-campus.example.edu/terms"

    // UX hint only — authoritative domain allowlist enforcement occurs inside Cloud Functions.
    val domainHints: List<String>
        get() = BuildConfig.ALLOWED_DOMAIN_HINTS
            .split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

    const val MIN_NAME_LENGTH = 2
    const val MAX_NAME_LENGTH = 80
    const val MAX_DEPARTMENT_LENGTH = 100
    const val OTP_LENGTH = 6

    // Notification channels across all 5 parts
    const val CHANNEL_GENERAL = "prashna_general"
    const val CHANNEL_SECURITY = "prashna_security"
    const val CHANNEL_PROJECTS = "prashna_projects"
    const val CHANNEL_MODERATION = "prashna_moderation"

    // All 5 development parts active
    object FeatureFlags {
        const val ANONYMOUS_QA_ENABLED = true          // Part 3
        const val PROJECT_EVIDENCE_ENABLED = true      // Part 4
        const val PEER_ASSESSMENT_ENABLED = true       // Part 4
        const val ANALYTICS_MODERATION_ENABLED = true  // Part 5
    }
}
