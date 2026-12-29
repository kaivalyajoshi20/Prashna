# PRASHNA — Native Android Application (Parts 1–5 Complete)

PRASHNA is a verified multi-college academic platform built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM + Hilt DI**, and **Firebase** (Authentication, Cloud Firestore, Storage, Cloud Messaging, and Cloud Functions v2).

## Architecture & Modules

- **Part 1 — Foundation**: Gradle Kotlin DSL project, Hilt DI, dual-theme Material 3 (`Deep Academic Indigo #273B7A / #9EB2FF` and `Warm Amber #B45309 / #F59E0B`), network monitoring, validation, reusable components.
- **Part 2 — Authentication & College Ecosystem**: Password-free Google Sign-In via Credential Manager, separate backend-enforced college email OTP verification, multi-college hierarchy (`colleges` → `departments` → `courses` → `academicYear`), anti-self-escalation faculty onboarding (`faculty_approvals`), owner-only PII split (`users/private/info`).
- **Part 3 — Anonymous Questions & Academic Community**: Consistent HMAC-SHA256 campus aliases, zero `authorUid` in public docs, server-only `confidential_author_mappings`, audited faculty disclosure (`identity_access_logs`), threaded comments, deterministic voting, bookmarks, drafts, search, filters, and reports.
- **Part 4 — Project Assessment & Confidential Peer Evaluation**: Individual & group projects, milestones, versioned evidence uploads (25 MB cap, MIME allowlist, HTTPS links, SHA-256 checksum), assigned-faculty official approval queue (`submission_approvals` — distinct from Part 2 `faculty_approvals`), confidential 8-criterion peer evaluation (`peer_assessments` & `confidential_evaluator_mappings` locked to `allow read, write: if false`), hour-bucketed timestamps, k-anonymity minimum threshold before student-visible results.
- **Part 5 — Platform Super Admin, Moderation, Search, Notifications & Release**: Single platform-wide super admin (`platformAdmin` custom claim + locked `/admins/{uid}`), **immediate read-only restriction mode** (`RESTRICTED_READ_ONLY` enforced in Firestore rules, Storage rules, and Cloud Functions), content moderation queue, immutable `moderation_actions` & `security_audit_logs`, `platform_settings`, college-scoped global search, categorized deduplicated notifications, R8/ProGuard config, env-driven signing, and documentation.

## Tech Stack

- **Android**: Kotlin, Jetpack Compose, Material 3, Navigation Compose, Hilt DI, Coroutines/Flow, DataStore, Credential Manager, Play Integrity App Check.
- **Backend**: Firebase Auth, Cloud Firestore (39 collections + composite indexes), Cloud Storage, Cloud Messaging (FCM), Cloud Functions v2 (`asia-south1`).
- **Testing**: JUnit 4 / MockK / Turbine / Coroutines Test in `app/src/test/`.

## Firebase Setup

1. Create a Firebase project and register Android app package `com.prashna.app`.
2. Download `google-services.json` and place it at `android/app/google-services.json` (git-ignored; `build.gradle.kts` auto-applies the plugin when present).
3. Deploy Firestore rules, Storage rules, indexes, and Cloud Functions:
   ```bash
   cd android/firebase
   firebase deploy --only firestore:rules,firestore:indexes,storage:rules,functions
   ```
4. Configure transactional email delivery (e.g., SendGrid, AWS SES, or Trigger Email extension) inside `requestCollegeVerification` in `functions/src/index.ts`.
5. Configure the **server-side HMAC secret** for anonymous Q&A aliases before deploying Part 3 functions.

## Single Platform-Wide Super Admin Bootstrap

Mobile clients can **never** grant themselves admin privileges. Assign or revoke the `platformAdmin` custom claim using the trusted CLI script with Application Default Credentials:

```bash
GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json \
  node android/firebase/scripts/bootstrap-super-admin.mjs <FIREBASE_UID> grant
```

Use `revoke` in place of `grant` to remove access. Every grant/revoke writes an entry to `security_audit_logs`.

## Security Summary

- Default-deny global rule on Firestore and Storage.
- Zero `authorUid` on public Q&A docs; zero `evaluatorUid` on peer evaluations.
- Server-only lock (`allow read, write: if false`) on `otp_secrets`, `verified_college_emails`, `faculty_allowlist`, `confidential_author_mappings`, `confidential_evaluator_mappings`, and `peer_assessments`.
- Immediate read-only restriction mode blocks writes/uploads while preserving permitted read access and audit history.
- Strict cross-college isolation on every query, search, project, and report.
- Release signing credentials come solely from environment variables or untracked `local.properties` (see `android/.env.example`).

## Environment Variables

Copy `android/.env.example` into `android/local.properties` (never commit real secrets) or set the same keys in CI.

## Testing & Verification

Run unit tests locally with Android Studio or Gradle:
```bash
cd android
./gradlew testDebugUnitTest
```

## Release Build (Signed APK & Play Store AAB)

Once `google-services.json` and release signing environment variables are configured:
```bash
cd android
./gradlew assembleRelease   # Outputs app/build/outputs/apk/release/app-release.apk
./gradlew bundleRelease     # Outputs app/build/outputs/bundle/release/app-release.aab
```

> **Note**: This workspace sandbox does not include `kotlinc`, Android SDK, or Gradle, so APK/AAB binaries must be generated locally in Android Studio or CI with your signing keystore. Do not publish to Google Play without explicit review and approval.
