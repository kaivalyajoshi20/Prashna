# PRASHNA — Firebase & Android Studio Setup Guide (Parts 1 & 2)

This folder (`/android`) is a genuine native Kotlin + Jetpack Compose Android Studio project extended with Part 2 authentication, college email verification, multi-college ecosystem records, and RBAC security.

## Required Firebase Configuration

1. **Create or select a Firebase project** in the [Firebase Console](https://console.firebase.google.com/).
2. **Register the Android app**:
   - Package name: `com.prashna.app` (and `com.prashna.app.debug` for debug builds).
   - Add debug & release **SHA-1** and **SHA-256** signing fingerprints.
3. **Download `google-services.json`** to `android/app/google-services.json`.
4. **Enable Authentication → Google Sign-In**:
   - Copy the **Web client ID** into `android/local.properties`:
     ```properties
     PRASHNA_GOOGLE_WEB_CLIENT_ID=your-web-client-id.apps.googleusercontent.com
     PRASHNA_COLLEGE_DOMAINS=.edu,.ac.in
     PRASHNA_FUNCTIONS_REGION=asia-south1
     ```
5. **Deploy Cloud Firestore rules & indexes**:
   - Deploy `android/firebase/firestore.rules`.
   - Seed initial ecosystem records:
     - `colleges/{collegeId}`
     - `college_domains/{domainId}` (linking `domain` -> `collegeId`)
     - `departments/{departmentId}` (with `collegeId`)
     - `courses/{courseId}` (with `collegeId` and `departmentId`)
     - `admins/{uid}` (trusted reviewer UIDs)
     - Optional: `faculty_allowlist/{sha256(collegeEmail)}`
6. **Deploy Firebase Storage rules**: `android/firebase/storage.rules` (profile avatars + faculty credential proofs).
7. **Deploy Cloud Functions v2** from `android/firebase/functions/`:
   - `npm install && npm run deploy`
   - Connect your SMTP/SendGrid/SES sender inside `requestCollegeVerification`.
8. **Enable Firebase Cloud Messaging (FCM)** and **Firebase App Check (Play Integrity)** before production release.
