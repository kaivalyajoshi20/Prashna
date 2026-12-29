/**
 * PRASHNA — Trusted Backend Verification Contract (Firebase Cloud Functions v2 Blueprint)
 *
 * Deploy inside your separate Firebase Functions project (Node.js 20 + TypeScript).
 * All college email verification and student/faculty role assignments MUST execute
 * here using the Firebase Admin SDK — never inside the Android client alone.
 */

export interface VerifyCollegeEmailRequest {
  collegeEmail: string;
}

export interface VerifyCollegeEmailResponse {
  status: 'OTP_SENT' | 'VERIFIED' | 'DOMAIN_NOT_ALLOWED';
  institutionalDomain: string;
  requiresFacultyApproval: boolean;
  message: string;
}

export interface ConfirmVerificationCodeRequest {
  collegeEmail: string;
  code: string;
}

export interface SelectAccountTypeRequest {
  requestedRole: 'STUDENT' | 'FACULTY';
  department: string;
  employeeId?: string;
}

export interface SelectAccountTypeResponse {
  assignedRole: 'STUDENT' | 'FACULTY' | 'UNASSIGNED';
  facultyApproved: boolean;
  verificationStatus: 'PENDING' | 'VERIFIED' | 'REJECTED';
  message: string;
}

/**
 * Pseudocode flow to implement with firebase-functions/v2/https (onCall):
 *
 * 1. requestCollegeVerification(request):
 *    - Verify request.auth != null && App Check token is valid.
 *    - Normalize email & extract domain.
 *    - Query Firestore `institutionDomains` where active == true and domain matches.
 *    - If missing -> return DOMAIN_NOT_ALLOWED (never trust client domain hints).
 *    - Generate a CSPRNG 6-digit OTP, store its SHA-256 hash + 10-min TTL in
 *      `emailVerificationChallenges/{uid}` (Admin-only collection), and send email via SMTP/SendGrid.
 *
 * 2. confirmCollegeVerification(request):
 *    - Verify challenge hash using constant-time comparison, check TTL & attempt counter (<= 5).
 *    - Atomically update:
 *        users/{uid} -> { verificationStatus: 'VERIFIED', updatedAt: serverTimestamp }
 *        users/{uid}/private/info -> { collegeEmail, emailVerified: true, institutionalDomain, updatedAt }
 *    - Delete challenge document.
 *
 * 3. assignAccountType(request):
 *    - Read `users/{uid}` and verify verificationStatus == 'VERIFIED'.
 *    - If requestedRole === 'STUDENT':
 *        write accountType = 'STUDENT', facultyApproved = false.
 *    - If requestedRole === 'FACULTY':
 *        Check `facultyAllowlist/{sha256(collegeEmail)}` (Admin-managed collection).
 *        If allowlisted -> set accountType = 'FACULTY', facultyApproved = true, and set custom claim?
 *        (Firestore rules check the authoritative `users/{uid}` document directly.)
 *        Else -> create `facultyApprovalRequests/{uid}` and keep accountType = 'UNASSIGNED'
 *        until an institution administrator approves it.
 */
