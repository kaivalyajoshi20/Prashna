import * as crypto from 'crypto';
import * as admin from 'firebase-admin';
import { HttpsError, onCall } from 'firebase-functions/v2/https';

admin.initializeApp();
const db = admin.firestore();

const OTP_TTL_MS = 10 * 60 * 1000;
const RESEND_COOLDOWN_MS = 60 * 1000;
const MAX_OTP_ATTEMPTS = 5;
const EMAIL_REGEX = /^[a-z0-9._%+-]+@([a-z0-9.-]+\.[a-z]{2,})$/;

function sha256(value: string): string {
  return crypto.createHash('sha256').update(value).digest('hex');
}

function timingSafeHexEqual(a: string, b: string): boolean {
  const bufA = Buffer.from(a, 'hex');
  const bufB = Buffer.from(b, 'hex');
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function requireGoogleVerifiedAuth(request: { auth?: { uid: string; token: { email_verified?: boolean; email?: string } } }) {
  if (!request.auth?.uid) {
    throw new HttpsError('unauthenticated', 'Sign in with Google before continuing.');
  }
  if (!request.auth.token.email_verified) {
    throw new HttpsError('permission-denied', 'Your Google account email must be verified.');
  }
  return request.auth;
}

/**
 * 1. Request College Email Verification (OTP)
 * - Enforces approved `college_domains` allowlist server-side.
 * - Prevents duplicate accounts from claiming an already-verified college email.
 * - Enforces 60-second resend cooldown and stores only a salted SHA-256 OTP hash.
 */
export const requestCollegeVerification = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireGoogleVerifiedAuth(request);
  const rawEmail = String(request.data?.collegeEmail ?? '').trim().toLowerCase();
  const match = rawEmail.match(EMAIL_REGEX);
  if (!match) {
    throw new HttpsError('invalid-argument', 'Enter a valid college email address.');
  }
  const domain = match[1];

  const domainSnap = await db
    .collection('college_domains')
    .where('domain', '==', domain)
    .where('active', '==', true)
    .limit(1)
    .get();

  if (domainSnap.empty) {
    throw new HttpsError(
      'failed-precondition',
      `Domain "${domain}" is not approved for PRASHNA verification.`,
    );
  }

  const domainConfig = domainSnap.docs[0].data();
  const collegeId = String(domainConfig.collegeId);
  const emailHash = sha256(rawEmail);

  // Prevent duplicate accounts claiming the same verified college identity
  const existingClaim = await db.collection('verified_college_emails').doc(emailHash).get();
  if (existingClaim.exists && existingClaim.data()?.uid !== auth.uid) {
    throw new HttpsError(
      'already-exists',
      'This college email is already verified on another PRASHNA account.',
    );
  }

  const nowMs = Date.now();
  const secretRef = db.collection('otp_secrets').doc(auth.uid);
  const prevSecret = await secretRef.get();
  if (prevSecret.exists) {
    const resendAt = prevSecret.data()?.resendAvailableAtMs ?? 0;
    if (nowMs < resendAt) {
      const waitSec = Math.ceil((resendAt - nowMs) / 1000);
      throw new HttpsError('resource-exhausted', `Please wait ${waitSec}s before requesting another code.`);
    }
  }

  const otp = String(crypto.randomInt(100000, 1000000));
  const salt = crypto.randomBytes(16).toString('hex');
  const otpHash = sha256(`${salt}:${otp}`);
  const expiresAt = admin.firestore.Timestamp.fromMillis(nowMs + OTP_TTL_MS);
  const resendAvailableAt = admin.firestore.Timestamp.fromMillis(nowMs + RESEND_COOLDOWN_MS);

  const batch = db.batch();
  batch.set(secretRef, {
    uid: auth.uid,
    collegeEmail: rawEmail,
    collegeId,
    domain,
    salt,
    otpHash,
    attemptsRemaining: MAX_OTP_ATTEMPTS,
    expiresAtMs: nowMs + OTP_TTL_MS,
    resendAvailableAtMs: nowMs + RESEND_COOLDOWN_MS,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  const reqRef = db.collection('verification_requests').doc(auth.uid);
  batch.set(reqRef, {
    requestId: auth.uid,
    uid: auth.uid,
    collegeId,
    collegeEmail: rawEmail,
    domain,
    status: 'PENDING',
    attemptsRemaining: MAX_OTP_ATTEMPTS,
    expiresAt,
    resendAvailableAt,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  batch.set(
    db.collection('users').doc(auth.uid),
    {
      verificationStatus: 'PENDING',
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );

  await batch.commit();

  // TODO: Wire your transactional email provider (SendGrid, AWS SES, or Firebase Trigger Email extension)
  // to deliver `otp` to `rawEmail`. Never return the OTP in the callable HTTP response.
  return {
    status: 'OTP_SENT',
    collegeId,
    domain,
    institutionName: String(domainConfig.institutionName),
    expiresInSeconds: OTP_TTL_MS / 1000,
    resendCooldownSeconds: RESEND_COOLDOWN_MS / 1000,
    message: `Verification code sent to ${rawEmail}. It expires in 10 minutes.`,
  };
});

/**
 * 2. Confirm College Email Verification Code
 * - Performs constant-time hash comparison, TTL check, and max-attempt lockout.
 * - Atomically marks college email verified and reserves unique email hash.
 */
export const confirmCollegeVerification = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireGoogleVerifiedAuth(request);
  const rawEmail = String(request.data?.collegeEmail ?? '').trim().toLowerCase();
  const code = String(request.data?.code ?? '').trim();

  if (!/^\d{6}$/.test(code)) {
    throw new HttpsError('invalid-argument', 'Enter the 6-digit verification code.');
  }

  const secretRef = db.collection('otp_secrets').doc(auth.uid);
  const reqRef = db.collection('verification_requests').doc(auth.uid);
  const secretSnap = await secretRef.get();

  if (!secretSnap.exists) {
    throw new HttpsError('not-found', 'No active verification request found. Request a new code.');
  }

  const secret = secretSnap.data()!;
  if (secret.collegeEmail !== rawEmail) {
    throw new HttpsError('invalid-argument', 'Email does not match the active verification request.');
  }

  if (Date.now() > Number(secret.expiresAtMs)) {
    await db.batch()
      .update(reqRef, { status: 'EXPIRED', updatedAt: admin.firestore.FieldValue.serverTimestamp() })
      .update(db.collection('users').doc(auth.uid), {
        verificationStatus: 'EXPIRED',
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      })
      .delete(secretRef)
      .commit();
    throw new HttpsError('deadline-exceeded', 'This verification code has expired. Request a new code.');
  }

  const remaining = Number(secret.attemptsRemaining ?? 0);
  if (remaining <= 0) {
    throw new HttpsError('resource-exhausted', 'Too many invalid attempts. Request a new verification code.');
  }

  const candidateHash = sha256(`${secret.salt}:${code}`);
  if (!timingSafeHexEqual(candidateHash, String(secret.otpHash))) {
    const nextRemaining = Math.max(0, remaining - 1);
    const nextStatus = nextRemaining === 0 ? 'LOCKED' : 'PENDING';
    await db.batch()
      .update(secretRef, { attemptsRemaining: nextRemaining })
      .update(reqRef, {
        attemptsRemaining: nextRemaining,
        status: nextStatus,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      })
      .commit();
    throw new HttpsError(
      'invalid-argument',
      nextRemaining === 0
        ? 'Maximum attempts reached. Request a new verification code.'
        : `Invalid code. ${nextRemaining} attempt(s) remaining.`,
    );
  }

  const collegeSnap = await db.collection('colleges').doc(String(secret.collegeId)).get();
  const collegeName = collegeSnap.exists ? String(collegeSnap.data()?.name ?? '') : '';
  const emailHash = sha256(rawEmail);

  const batch = db.batch();
  batch.set(db.collection('verified_college_emails').doc(emailHash), {
    uid: auth.uid,
    collegeId: secret.collegeId,
    verifiedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(reqRef, {
    status: 'VERIFIED',
    attemptsRemaining: remaining,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(
    db.collection('users').doc(auth.uid),
    {
      collegeId: secret.collegeId,
      collegeName,
      verificationStatus: 'VERIFIED',
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );
  batch.set(
    db.collection('users').doc(auth.uid).collection('private').doc('info'),
    {
      uid: auth.uid,
      collegeEmail: rawEmail,
      collegeEmailVerified: true,
      institutionalDomain: secret.domain,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );
  batch.delete(secretRef);
  await batch.commit();

  return { status: 'VERIFIED', collegeId: secret.collegeId, collegeName };
});

/**
 * 3. Complete Student Onboarding (Strict college hierarchy validation)
 */
export const completeStudentOnboarding = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireGoogleVerifiedAuth(request);
  const userRef = db.collection('users').doc(auth.uid);
  const userSnap = await userRef.get();
  if (!userSnap.exists || userSnap.data()?.verificationStatus !== 'VERIFIED') {
    throw new HttpsError('failed-precondition', 'Verify your college email before onboarding.');
  }

  const collegeId = String(userSnap.data()?.collegeId ?? '');
  const departmentId = String(request.data?.departmentId ?? '').trim();
  const courseId = String(request.data?.courseId ?? '').trim();
  const academicYear = String(request.data?.academicYear ?? '').trim();
  const fullName = String(request.data?.fullName ?? '').trim().slice(0, 80);
  const rollNumber = String(request.data?.rollNumber ?? '').trim().slice(0, 60);

  const validYears = ['YEAR_1', 'YEAR_2', 'YEAR_3', 'YEAR_4', 'POSTGRADUATE', 'DOCTORAL'];
  if (!validYears.includes(academicYear) || fullName.length < 2) {
    throw new HttpsError('invalid-argument', 'Provide your full name and valid academic year.');
  }

  const [collegeSnap, deptSnap, courseSnap] = await Promise.all([
    db.collection('colleges').doc(collegeId).get(),
    db.collection('departments').doc(departmentId).get(),
    db.collection('courses').doc(courseId).get(),
  ]);

  if (!collegeSnap.exists || !deptSnap.exists || !courseSnap.exists) {
    throw new HttpsError('not-found', 'Selected college, department, or course does not exist.');
  }
  if (deptSnap.data()?.collegeId !== collegeId || courseSnap.data()?.collegeId !== collegeId) {
    throw new HttpsError('permission-denied', 'Cross-college department or course selection is prohibited.');
  }
  if (courseSnap.data()?.departmentId !== departmentId) {
    throw new HttpsError('invalid-argument', 'Selected course does not belong to the chosen department.');
  }

  const membershipId = `${auth.uid}_${collegeId}`;
  const batch = db.batch();
  batch.set(db.collection('memberships').doc(membershipId), {
    membershipId,
    uid: auth.uid,
    collegeId,
    departmentId,
    courseId,
    academicYear,
    role: 'STUDENT',
    status: 'ACTIVE',
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(
    userRef,
    {
      fullName,
      collegeName: String(collegeSnap.data()?.name ?? ''),
      departmentId,
      department: String(deptSnap.data()?.name ?? ''),
      courseId,
      courseName: String(courseSnap.data()?.name ?? ''),
      academicYear,
      accountType: 'STUDENT',
      facultyApprovalStatus: 'NONE',
      facultyApproved: false,
      onboardingCompleted: true,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );
  if (rollNumber) {
    batch.set(
      userRef.collection('private').doc('info'),
      { rollOrEmployeeId: rollNumber, updatedAt: admin.firestore.FieldValue.serverTimestamp() },
      { merge: true },
    );
  }
  await batch.commit();

  return { status: 'ACTIVE', accountType: 'STUDENT', membershipId };
});

/**
 * 4. Submit Faculty Onboarding (Anti-self-escalation gate)
 * Never grants facultyApproved=true from client input alone.
 */
export const submitFacultyOnboarding = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireGoogleVerifiedAuth(request);
  const userRef = db.collection('users').doc(auth.uid);
  const piiRef = userRef.collection('private').doc('info');
  const [userSnap, piiSnap] = await Promise.all([userRef.get(), piiRef.get()]);

  if (!userSnap.exists || userSnap.data()?.verificationStatus !== 'VERIFIED') {
    throw new HttpsError('failed-precondition', 'Verify your college email before requesting faculty access.');
  }

  const collegeId = String(userSnap.data()?.collegeId ?? '');
  const collegeEmail = String(piiSnap.data()?.collegeEmail ?? '').toLowerCase();
  const departmentId = String(request.data?.departmentId ?? '').trim();
  const fullName = String(request.data?.fullName ?? '').trim().slice(0, 80);
  const designation = String(request.data?.designation ?? 'Faculty Member').trim().slice(0, 80);
  const employeeId = String(request.data?.employeeId ?? '').trim().slice(0, 60);
  const credentialStoragePath = String(request.data?.credentialStoragePath ?? '').trim().slice(0, 320);

  const deptSnap = await db.collection('departments').doc(departmentId).get();
  if (!deptSnap.exists || deptSnap.data()?.collegeId !== collegeId) {
    throw new HttpsError('permission-denied', 'Department must belong to your verified college.');
  }

  const allowlistSnap = await db.collection('faculty_allowlist').doc(sha256(collegeEmail)).get();
  const isAllowlisted = allowlistSnap.exists && allowlistSnap.data()?.collegeId === collegeId;

  const membershipId = `${auth.uid}_${collegeId}`;
  const approvalId = membershipId;
  const batch = db.batch();

  batch.set(db.collection('faculty_approvals').doc(approvalId), {
    approvalId,
    uid: auth.uid,
    collegeId,
    departmentId,
    designation,
    employeeId,
    credentialStoragePath,
    status: isAllowlisted ? 'APPROVED' : 'PENDING_REVIEW',
    reviewedByAdminUid: isAllowlisted ? 'SYSTEM_ALLOWLIST' : '',
    reviewNotes: isAllowlisted ? 'Matched verified college faculty allowlist.' : '',
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  batch.set(db.collection('memberships').doc(membershipId), {
    membershipId,
    uid: auth.uid,
    collegeId,
    departmentId,
    courseId: '',
    academicYear: 'FACULTY',
    role: 'FACULTY',
    status: isAllowlisted ? 'ACTIVE' : 'PENDING_APPROVAL',
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  batch.set(
    userRef,
    {
      fullName,
      departmentId,
      department: String(deptSnap.data()?.name ?? ''),
      academicYear: 'FACULTY',
      accountType: isAllowlisted ? 'FACULTY' : 'UNASSIGNED',
      facultyApprovalStatus: isAllowlisted ? 'APPROVED' : 'PENDING_REVIEW',
      facultyApproved: isAllowlisted,
      onboardingCompleted: true,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );

  if (employeeId) {
    batch.set(
      piiRef,
      { rollOrEmployeeId: employeeId, updatedAt: admin.firestore.FieldValue.serverTimestamp() },
      { merge: true },
    );
  }

  await batch.commit();

  return {
    status: isAllowlisted ? 'APPROVED' : 'PENDING_REVIEW',
    facultyApproved: isAllowlisted,
    message: isAllowlisted
      ? 'Faculty status verified against institutional allowlist.'
      : 'Faculty request submitted for administrator review. Privileged access stays disabled until approved.',
  };
});

/**
 * 5. Admin-Only Faculty Approval Review
 */
export const reviewFacultyApproval = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireGoogleVerifiedAuth(request);
  const adminSnap = await db.collection('admins').doc(auth.uid).get();
  if (!adminSnap.exists) {
    throw new HttpsError('permission-denied', 'Only institution administrators can review faculty requests.');
  }

  const approvalId = String(request.data?.approvalId ?? '');
  const decision = String(request.data?.decision ?? '');
  const reviewNotes = String(request.data?.reviewNotes ?? '').slice(0, 300);

  if (!['APPROVED', 'REJECTED'].includes(decision)) {
    throw new HttpsError('invalid-argument', 'Decision must be APPROVED or REJECTED.');
  }

  const approvalRef = db.collection('faculty_approvals').doc(approvalId);
  const approvalSnap = await approvalRef.get();
  if (!approvalSnap.exists) {
    throw new HttpsError('not-found', 'Faculty approval request not found.');
  }

  const targetUid = String(approvalSnap.data()?.uid);
  const collegeId = String(approvalSnap.data()?.collegeId);
  const approved = decision === 'APPROVED';

  const batch = db.batch();
  batch.update(approvalRef, {
    status: decision,
    reviewedByAdminUid: auth.uid,
    reviewNotes,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(db.collection('memberships').doc(`${targetUid}_${collegeId}`), {
    status: approved ? 'ACTIVE' : 'SUSPENDED',
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(db.collection('users').doc(targetUid), {
    accountType: approved ? 'FACULTY' : 'UNASSIGNED',
    facultyApprovalStatus: decision,
    facultyApproved: approved,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();

  return { status: decision, targetUid };
});

// Part 3: Anonymous Questions & Academic Community Cloud Functions
export {
  getMyAnonymousIdentity,
  publishQuestion,
  updateQuestion,
  deleteQuestion,
  postAnswer,
  updateAnswer,
  deleteAnswer,
  markAnswerStatus,
  postComment,
  updateComment,
  deleteComment,
  toggleVote,
  submitContentReport,
  discloseQuestionAuthor,
  recordQuestionView,
} from './community';

// Part 4: Project Assessment, Faculty Approval & Confidential Peer Evaluation
export {
  createProject,
  addProjectMember,
  upsertProjectMilestone,
  submitProjectEvidence,
  reviewProjectSubmission,
  submitPeerEvaluation,
  getIndividualPeerEvaluationsForFaculty,
} from './projects';

// Part 5: Platform Super Admin, Moderation, Read-Only Restriction & Global Search
export {
  upsertCollege,
  upsertCollegeDomain,
  upsertDepartmentOrCourse,
  setUserAccountStatus,
  moderateReportedContent,
  updatePlatformSettings,
  globalCampusSearch,
} from './admin';


