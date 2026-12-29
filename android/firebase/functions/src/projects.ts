import * as crypto from 'crypto';
import * as admin from 'firebase-admin';
import { HttpsError, onCall } from 'firebase-functions/v2/https';

const db = admin.firestore();

const ALLOWED_SUBMISSION_STATUSES = new Set([
  'DRAFT',
  'SUBMITTED',
  'UNDER_REVIEW',
  'ADDITIONAL_EVIDENCE_REQUIRED',
  'APPROVED',
  'REJECTED',
  'RESUBMITTED',
]);

const ALLOWED_EVIDENCE_MIMES = new Set([
  'application/pdf',
  'image/png',
  'image/jpeg',
  'image/webp',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  'application/vnd.openxmlformats-officedocument.presentationml.presentation',
]);

const DEFAULT_MIN_EVALUATIONS = 3;

function requireAuth(request: { auth?: { uid: string; token: { email_verified?: boolean; email?: string } } }) {
  if (!request.auth?.uid) {
    throw new HttpsError('unauthenticated', 'Sign in with Google before continuing.');
  }
  if (!request.auth.token.email_verified) {
    throw new HttpsError('permission-denied', 'Your Google account email must be verified.');
  }
  return request.auth;
}

async function requireCollegeMember(uid: string, collegeId: string) {
  if (!collegeId || !/^[a-zA-Z0-9_-]{1,128}$/.test(collegeId)) {
    throw new HttpsError('invalid-argument', 'Valid college ID required.');
  }
  const [userSnap, memSnap] = await Promise.all([
    db.collection('users').doc(uid).get(),
    db.collection('memberships').doc(`${uid}_${collegeId}`).get(),
  ]);
  if (!userSnap.exists || userSnap.data()?.verificationStatus !== 'VERIFIED') {
    throw new HttpsError('failed-precondition', 'Verify your college email first.');
  }
  if (!memSnap.exists || memSnap.data()?.status !== 'ACTIVE') {
    throw new HttpsError('permission-denied', 'You do not belong to this college community.');
  }
  const user = userSnap.data()!;
  const membership = memSnap.data()!;
  const isAuthorizedFaculty =
    user.accountType === 'FACULTY' &&
    user.facultyApproved === true &&
    membership.role === 'FACULTY';
  return { user, membership, isAuthorizedFaculty };
}

function assertHttpsUrl(raw: string, fieldName: string): string {
  const val = raw.trim();
  if (!val) return '';
  let parsed: URL;
  try {
    parsed = new URL(val);
  } catch {
    throw new HttpsError('invalid-argument', `${fieldName} must be a valid HTTPS URL.`);
  }
  if (parsed.protocol !== 'https:') {
    throw new HttpsError('invalid-argument', `${fieldName} must use https://.`);
  }
  return parsed.toString().slice(0, 512);
}

async function logProjectActivity(
  projectId: string,
  collegeId: string,
  action: string,
  summary: string,
  actorUid: string,
  actorRole: string,
  metadata: Record<string, string | number | boolean> = {},
) {
  const ref = db.collection('project_activity_logs').doc();
  await ref.set({
    logId: ref.id,
    projectId,
    collegeId,
    action,
    summary: summary.slice(0, 240),
    actorUid,
    actorRole,
    metadata,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
}

async function sendProjectNotification(
  recipientUid: string,
  collegeId: string,
  type: 'PROJECT_INVITE' | 'SUBMISSION_UPDATE' | 'FACULTY_DECISION' | 'EVIDENCE_REQUEST' | 'PEER_ASSIGNMENT' | 'ASSESSMENT_COMPLETE' | 'ACADEMIC_DISCUSSION',
  title: string,
  body: string,
  referenceId: string,
) {
  const ref = db.collection('notifications').doc();
  await ref.set({
    notificationId: ref.id,
    recipientUid,
    collegeId,
    type,
    title: title.slice(0, 120),
    body: body.slice(0, 240),
    questionId: referenceId,
    isRead: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  const pii = await db.collection('users').doc(recipientUid).collection('private').doc('info').get();
  const token = pii.data()?.fcmToken;
  if (typeof token === 'string' && token.length > 10) {
    await admin.messaging().send({
      token,
      notification: { title: title.slice(0, 80), body: body.slice(0, 160) },
      data: { type, referenceId, collegeId },
    }).catch(() => undefined);
  }
}

async function requireAssignedFaculty(uid: string, projectId: string, collegeId: string) {
  const member = await requireCollegeMember(uid, collegeId);
  if (!member.isAuthorizedFaculty) {
    throw new HttpsError('permission-denied', 'Only approved faculty members can perform this action.');
  }
  const assignSnap = await db.collection('faculty_assignments').doc(`${projectId}_${uid}`).get();
  if (!assignSnap.exists || assignSnap.data()?.active !== true) {
    throw new HttpsError('permission-denied', 'You are not assigned to supervise or review this project.');
  }
  return member;
}

/**
 * 1. Create Project (individual or group) + initial team leader membership + optional supervisor assignment
 */
export const createProject = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireAuth(request);
  const collegeId = String(request.data?.collegeId ?? '').trim();
  const member = await requireCollegeMember(auth.uid, collegeId);

  const title = String(request.data?.title ?? '').trim().slice(0, 160);
  const description = String(request.data?.description ?? '').trim().slice(0, 4000);
  const subject = String(request.data?.subject ?? '').trim().slice(0, 80);
  const departmentId = String(request.data?.departmentId ?? '').trim();
  const semester = String(request.data?.semester ?? '').trim().slice(0, 32);
  const objectives = Array.isArray(request.data?.objectives)
    ? request.data.objectives.map((o: unknown) => String(o).trim().slice(0, 200)).filter(Boolean).slice(0, 10)
    : [];
  const deadlineEpochMs = Number(request.data?.deadlineEpochMs ?? 0);
  const isGroupProject = Boolean(request.data?.isGroupProject);

  if (title.length < 5 || description.length < 15 || !subject || !departmentId) {
    throw new HttpsError('invalid-argument', 'Provide project title, description, subject, and department.');
  }

  const deptSnap = await db.collection('departments').doc(departmentId).get();
  if (!deptSnap.exists || deptSnap.data()?.collegeId !== collegeId) {
    throw new HttpsError('permission-denied', 'Department must belong to your verified college.');
  }

  const projRef = db.collection('projects').doc();
  const projectId = projRef.id;
  const batch = db.batch();

  batch.set(projRef, {
    projectId,
    collegeId,
    departmentId,
    departmentName: String(deptSnap.data()?.name ?? ''),
    subject,
    semester: semester || 'Semester 1',
    title,
    description,
    objectives,
    isGroupProject,
    ownerUid: auth.uid,
    memberUids: [auth.uid],
    assignedFacultyUids: [],
    status: 'ACTIVE',
    latestApprovalStatus: 'DRAFT',
    milestoneCount: 0,
    completedMilestones: 0,
    submissionCount: 0,
    progressPercent: 0,
    deadlineEpochMs: Number.isFinite(deadlineEpochMs) ? deadlineEpochMs : 0,
    archived: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  batch.set(db.collection('project_members').doc(`${projectId}_${auth.uid}`), {
    memberId: `${projectId}_${auth.uid}`,
    projectId,
    collegeId,
    uid: auth.uid,
    displayName: String(member.user.fullName ?? 'Student'),
    role: 'LEADER',
    status: 'ACTIVE',
    joinedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  await batch.commit();
  await logProjectActivity(projectId, collegeId, 'PROJECT_CREATED', `Created project "${title}"`, auth.uid, 'STUDENT');
  return { projectId, status: 'ACTIVE' };
});

/**
 * 2. Add Team Member (validates same-college active membership & prevents duplicates)
 */
export const addProjectMember = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireAuth(request);
  const projectId = String(request.data?.projectId ?? '').trim();
  const memberUid = String(request.data?.memberUid ?? '').trim();
  const role = String(request.data?.role ?? 'MEMBER').trim().slice(0, 32);

  const projRef = db.collection('projects').doc(projectId);
  const projSnap = await projRef.get();
  if (!projSnap.exists) throw new HttpsError('not-found', 'Project not found.');
  const collegeId = String(projSnap.data()?.collegeId);

  const callerMemberSnap = await db.collection('project_members').doc(`${projectId}_${auth.uid}`).get();
  if (!callerMemberSnap.exists || callerMemberSnap.data()?.role !== 'LEADER') {
    throw new HttpsError('permission-denied', 'Only the project leader can add team members.');
  }

  const targetCollegeMember = await requireCollegeMember(memberUid, collegeId);
  const memRef = db.collection('project_members').doc(`${projectId}_${memberUid}`);
  const existing = await memRef.get();
  if (existing.exists) {
    throw new HttpsError('already-exists', 'This student is already on the project team.');
  }

  const batch = db.batch();
  batch.set(memRef, {
    memberId: `${projectId}_${memberUid}`,
    projectId,
    collegeId,
    uid: memberUid,
    displayName: String(targetCollegeMember.user.fullName ?? 'Student'),
    role: role || 'MEMBER',
    status: 'ACTIVE',
    joinedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(projRef, {
    memberUids: admin.firestore.FieldValue.arrayUnion(memberUid),
    isGroupProject: true,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();

  await sendProjectNotification(
    memberUid,
    collegeId,
    'PROJECT_INVITE',
    'Added to academic project',
    `You joined "${String(projSnap.data()?.title ?? '')}" as ${role}.`,
    projectId,
  );
  await logProjectActivity(projectId, collegeId, 'MEMBER_ADDED', `Added team member as ${role}`, auth.uid, 'LEADER');
  return { added: true };
});

/**
 * 3. Create / Toggle Project Milestone + recalculate progressPercent
 */
export const upsertProjectMilestone = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireAuth(request);
  const projectId = String(request.data?.projectId ?? '').trim();
  const milestoneId = String(request.data?.milestoneId ?? '').trim();
  const title = String(request.data?.title ?? '').trim().slice(0, 120);
  const dueEpochMs = Number(request.data?.dueEpochMs ?? 0);
  const completed = Boolean(request.data?.completed);

  const projRef = db.collection('projects').doc(projectId);
  const projSnap = await projRef.get();
  if (!projSnap.exists) throw new HttpsError('not-found', 'Project not found.');
  const collegeId = String(projSnap.data()?.collegeId);
  const memberUids = (projSnap.data()?.memberUids as string[]) ?? [];
  if (!memberUids.includes(auth.uid)) {
    throw new HttpsError('permission-denied', 'Only project team members can manage milestones.');
  }

  const ref = milestoneId
    ? db.collection('project_milestones').doc(milestoneId)
    : db.collection('project_milestones').doc();

  await ref.set(
    {
      milestoneId: ref.id,
      projectId,
      collegeId,
      title: title || 'Milestone',
      dueEpochMs: Number.isFinite(dueEpochMs) ? dueEpochMs : 0,
      completed,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );

  const allSnap = await db.collection('project_milestones').where('projectId', '==', projectId).get();
  const total = allSnap.size;
  const done = allSnap.docs.filter((d) => d.data()?.completed === true).length;
  const progress = total > 0 ? Math.round((done / total) * 100) : 0;

  await projRef.update({
    milestoneCount: total,
    completedMilestones: done,
    progressPercent: progress,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  await logProjectActivity(
    projectId,
    collegeId,
    completed ? 'MILESTONE_COMPLETED' : 'MILESTONE_UPDATED',
    `${completed ? 'Completed' : 'Updated'} milestone "${title}"`,
    auth.uid,
    'STUDENT',
  );
  return { milestoneId: ref.id, progressPercent: progress };
});

/**
 * 4. Submit Versioned Project Evidence
 * - Never overwrites previous submissions! Automatically increments version number.
 * - Peer assessment can NEVER set official approval status.
 */
export const submitProjectEvidence = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireAuth(request);
  const projectId = String(request.data?.projectId ?? '').trim();
  const milestoneId = String(request.data?.milestoneId ?? '').trim();
  const title = String(request.data?.title ?? '').trim().slice(0, 160);
  const description = String(request.data?.description ?? '').trim().slice(0, 3000);
  const repoUrl = assertHttpsUrl(String(request.data?.repoUrl ?? ''), 'Repository URL');
  const videoUrl = assertHttpsUrl(String(request.data?.videoUrl ?? ''), 'Video URL');
  const demoUrl = assertHttpsUrl(String(request.data?.demoUrl ?? ''), 'Demo URL');
  const isResubmission = Boolean(request.data?.isResubmission);
  const rawEvidence = Array.isArray(request.data?.evidenceItems) ? request.data.evidenceItems : [];

  const projRef = db.collection('projects').doc(projectId);
  const projSnap = await projRef.get();
  if (!projSnap.exists) throw new HttpsError('not-found', 'Project not found.');
  const collegeId = String(projSnap.data()?.collegeId);
  await requireCollegeMember(auth.uid, collegeId);

  const memberUids = (projSnap.data()?.memberUids as string[]) ?? [];
  if (!memberUids.includes(auth.uid)) {
    throw new HttpsError('permission-denied', 'Only project team members may submit evidence.');
  }
  if (title.length < 5 || description.length < 15) {
    throw new HttpsError('invalid-argument', 'Submission title and description are required.');
  }
  if (rawEvidence.length > 8) {
    throw new HttpsError('invalid-argument', 'Maximum 8 evidence files per submission version.');
  }

  const expectedPrefix = `evidence/${collegeId}/${projectId}/`;
  const validatedFiles = rawEvidence.map((item) => {
    const o = item as Record<string, unknown>;
    const fileName = String(o?.fileName ?? '').trim().slice(0, 128);
    const mimeType = String(o?.mimeType ?? '').trim().toLowerCase();
    const sizeBytes = Number(o?.sizeBytes ?? 0);
    const storagePath = String(o?.storagePath ?? '').trim().slice(0, 320);
    const sha256Checksum = String(o?.sha256Checksum ?? '').trim().slice(0, 64);
    if (!fileName || !/^[a-zA-Z0-9._-]+$/.test(fileName) || fileName.includes('..')) {
      throw new HttpsError('invalid-argument', `Unsafe filename: ${fileName}`);
    }
    if (!ALLOWED_EVIDENCE_MIMES.has(mimeType)) {
      throw new HttpsError('invalid-argument', `Unsupported evidence MIME type: ${mimeType}`);
    }
    if (!Number.isFinite(sizeBytes) || sizeBytes <= 0 || sizeBytes > 25 * 1024 * 1024) {
      throw new HttpsError('invalid-argument', 'Evidence files must be 25 MB or smaller.');
    }
    if (!storagePath.startsWith(expectedPrefix) || storagePath.includes('..')) {
      throw new HttpsError('permission-denied', 'Evidence storage path must belong to this project.');
    }
    return {
      evidenceId: crypto.randomUUID(),
      fileName,
      mimeType,
      sizeBytes,
      storagePath,
      sha256Checksum,
    };
  });

  const nextVersion = Number(projSnap.data()?.submissionCount ?? 0) + 1;
  const subRef = db.collection('project_submissions').doc();
  const submissionId = subRef.id;
  const status = isResubmission || nextVersion > 1 ? 'RESUBMITTED' : 'SUBMITTED';

  const batch = db.batch();
  batch.set(subRef, {
    submissionId,
    projectId,
    collegeId,
    milestoneId,
    version: nextVersion,
    title,
    description,
    repoUrl,
    videoUrl,
    demoUrl,
    evidenceCount: validatedFiles.length,
    status,
    submittedByUid: auth.uid,
    facultyFeedback: '',
    officialApprovalGranted: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  for (const file of validatedFiles) {
    batch.set(db.collection('submission_evidence').doc(file.evidenceId), {
      ...file,
      submissionId,
      projectId,
      collegeId,
      version: nextVersion,
      uploadedByUid: auth.uid,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  }

  batch.update(projRef, {
    submissionCount: nextVersion,
    latestSubmissionId: submissionId,
    latestApprovalStatus: status,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  await batch.commit();

  // Notify assigned faculty supervisors
  const assignedFaculty = (projSnap.data()?.assignedFacultyUids as string[]) ?? [];
  for (const fUid of assignedFaculty) {
    await sendProjectNotification(
      fUid,
      collegeId,
      'SUBMISSION_UPDATE',
      `Evidence v${nextVersion} ${status.toLowerCase()}`,
      `Project "${String(projSnap.data()?.title ?? '')}" awaits review.`,
      projectId,
    );
  }

  await logProjectActivity(
    projectId,
    collegeId,
    status === 'RESUBMITTED' ? 'EVIDENCE_RESUBMITTED' : 'EVIDENCE_SUBMITTED',
    `Submitted evidence version v${nextVersion}: "${title}"`,
    auth.uid,
    'STUDENT',
    { version: nextVersion, submissionId },
  );

  return { submissionId, version: nextVersion, status };
});

/**
 * 5. Faculty Official Approval / Rejection / Additional Evidence Request
 * - Strictly restricted to approved faculty ASSIGNED to the exact project.
 * - Writes immutable record into `submission_approvals` (separate from Part 2 `faculty_approvals`).
 */
export const reviewProjectSubmission = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireAuth(request);
  const submissionId = String(request.data?.submissionId ?? '').trim();
  const decision = String(request.data?.decision ?? '').trim();
  const feedback = String(request.data?.feedback ?? '').trim().slice(0, 1500);
  const evidenceInsufficient = Boolean(request.data?.evidenceInsufficient);

  if (!['UNDER_REVIEW', 'ADDITIONAL_EVIDENCE_REQUIRED', 'APPROVED', 'REJECTED'].includes(decision) || !ALLOWED_SUBMISSION_STATUSES.has(decision)) {
    throw new HttpsError('invalid-argument', 'Invalid faculty review decision.');
  }
  if ((decision === 'REJECTED' || decision === 'ADDITIONAL_EVIDENCE_REQUIRED') && feedback.length < 10) {
    throw new HttpsError('invalid-argument', 'Provide constructive feedback (at least 10 characters).');
  }

  const subRef = db.collection('project_submissions').doc(submissionId);
  const subSnap = await subRef.get();
  if (!subSnap.exists) throw new HttpsError('not-found', 'Submission not found.');
  const projectId = String(subSnap.data()?.projectId);
  const collegeId = String(subSnap.data()?.collegeId);

  await requireAssignedFaculty(auth.uid, projectId, collegeId);

  const approvalRef = db.collection('submission_approvals').doc();
  const batch = db.batch();
  batch.set(approvalRef, {
    approvalId: approvalRef.id,
    submissionId,
    projectId,
    collegeId,
    version: Number(subSnap.data()?.version ?? 1),
    facultyUid: auth.uid,
    decision,
    feedback,
    evidenceInsufficient,
    decidedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(subRef, {
    status: decision,
    facultyFeedback: feedback,
    evidenceInsufficient,
    officialApprovalGranted: decision === 'APPROVED',
    reviewedByFacultyUid: auth.uid,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(db.collection('projects').doc(projectId), {
    latestApprovalStatus: decision,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();

  const projSnap = await db.collection('projects').doc(projectId).get();
  const memberUids = (projSnap.data()?.memberUids as string[]) ?? [];
  for (const mUid of memberUids) {
    await sendProjectNotification(
      mUid,
      collegeId,
      decision === 'ADDITIONAL_EVIDENCE_REQUIRED' ? 'EVIDENCE_REQUEST' : 'FACULTY_DECISION',
      `Submission ${decision.replace(/_/g, ' ').toLowerCase()}`,
      feedback.slice(0, 140) || 'Your faculty reviewer updated your project submission.',
      projectId,
    );
  }

  await logProjectActivity(
    projectId,
    collegeId,
    `FACULTY_${decision}`,
    `Faculty set v${Number(subSnap.data()?.version ?? 1)} to ${decision}`,
    auth.uid,
    'FACULTY',
    { approvalId: approvalRef.id, submissionId },
  );

  return { approvalId: approvalRef.id, status: decision };
});

/**
 * 6. Submit Confidential Peer Evaluation
 * - Blocks self-evaluation (evaluator cannot be a member of the evaluated project).
 * - Blocks duplicate evaluation using deterministic assignment & mapping IDs.
 * - NEVER stores evaluatorUid inside `peer_assessments` (isolated inside `confidential_evaluator_mappings`).
 * - Buckets timestamp to the hour to prevent metadata timing correlation.
 * - Computes aggregated `assessment_results` ONLY when `minEvaluationsRequired` threshold is reached.
 */
export const submitPeerEvaluation = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireAuth(request);
  const campaignId = String(request.data?.campaignId ?? '').trim();
  const projectId = String(request.data?.projectId ?? '').trim();
  const submissionId = String(request.data?.submissionId ?? '').trim();
  const scoresRaw = (request.data?.criterionScores ?? {}) as Record<string, unknown>;
  const writtenFeedback = String(request.data?.writtenFeedback ?? '').trim().slice(0, 1500);
  const improvementSuggestion = String(request.data?.improvementSuggestion ?? '').trim().slice(0, 800);

  const [campaignSnap, projSnap] = await Promise.all([
    db.collection('peer_assessment_campaigns').doc(campaignId).get(),
    db.collection('projects').doc(projectId).get(),
  ]);
  if (!campaignSnap.exists || !projSnap.exists) {
    throw new HttpsError('not-found', 'Assessment campaign or project not found.');
  }

  const collegeId = String(projSnap.data()?.collegeId);
  await requireCollegeMember(auth.uid, collegeId);

  if (campaignSnap.data()?.collegeId !== collegeId) {
    throw new HttpsError('permission-denied', 'Cross-college evaluation is prohibited.');
  }

  // Block self-evaluation
  const memberUids = (projSnap.data()?.memberUids as string[]) ?? [];
  if (memberUids.includes(auth.uid)) {
    throw new HttpsError('permission-denied', 'Self-evaluation of your own project is prohibited.');
  }

  // Verify explicit assignment
  const assignmentId = `${campaignId}_${projectId}_${auth.uid}`;
  const assignmentRef = db.collection('peer_assessment_assignments').doc(assignmentId);
  const assignmentSnap = await assignmentRef.get();
  if (!assignmentSnap.exists) {
    throw new HttpsError('permission-denied', 'You are not assigned to evaluate this project.');
  }
  if (assignmentSnap.data()?.status === 'COMPLETED') {
    throw new HttpsError('already-exists', 'You have already submitted an evaluation for this assignment.');
  }

  // Validate numeric criterion ratings (1..5)
  const criterionScores: Record<string, number> = {};
  let scoreTotal = 0;
  let scoreCount = 0;
  for (const [key, rawVal] of Object.entries(scoresRaw)) {
    const num = Number(rawVal);
    if (!Number.isFinite(num) || num < 1 || num > 5) {
      throw new HttpsError('invalid-argument', `Criterion "${key}" score must be between 1 and 5.`);
    }
    criterionScores[key.slice(0, 48)] = num;
    scoreTotal += num;
    scoreCount += 1;
  }
  if (scoreCount === 0 || writtenFeedback.length < 10) {
    throw new HttpsError('invalid-argument', 'Provide criterion scores and constructive written feedback.');
  }

  const opaqueEvalId = `eval_${crypto.randomBytes(12).toString('hex')}`;
  const mappingHash = crypto.createHash('sha256').update(`${campaignId}:${projectId}:${auth.uid}`).digest('hex');
  const hourBucketMs = Math.floor(Date.now() / (60 * 60 * 1000)) * (60 * 60 * 1000);
  const overallScore = Number((scoreTotal / scoreCount).toFixed(2));

  const batch = db.batch();
  // De-identified assessment doc (ZERO evaluatorUid, randomized ID, bucketed hour timestamp)
  batch.set(db.collection('peer_assessments').doc(opaqueEvalId), {
    evaluationId: opaqueEvalId,
    campaignId,
    projectId,
    submissionId,
    collegeId,
    criterionScores,
    overallScore,
    writtenFeedback,
    improvementSuggestion,
    submittedBucketMs: hourBucketMs,
    valid: true,
  });

  // Server-only confidential evaluator mapping (allow read, write: if false)
  batch.set(db.collection('confidential_evaluator_mappings').doc(mappingHash), {
    mappingId: mappingHash,
    evaluationId: opaqueEvalId,
    campaignId,
    projectId,
    collegeId,
    evaluatorUid: auth.uid,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  batch.update(assignmentRef, {
    status: 'COMPLETED',
    completedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  await batch.commit();

  // Recompute anonymized aggregated results (enforcing minimum k-anonymity threshold)
  const minRequired = Math.max(2, Number(campaignSnap.data()?.minEvaluationsRequired ?? DEFAULT_MIN_EVALUATIONS));
  const evalsSnap = await db.collection('peer_assessments')
    .where('campaignId', '==', campaignId)
    .where('projectId', '==', projectId)
    .where('valid', '==', true)
    .get();

  const count = evalsSnap.size;
  const thresholdMet = count >= minRequired;
  const criterionTotals: Record<string, { sum: number; n: number }> = {};
  const suggestions: string[] = [];
  let totalOverall = 0;

  for (const d of evalsSnap.docs) {
    const data = d.data();
    totalOverall += Number(data.overallScore ?? 0);
    const sc = (data.criterionScores ?? {}) as Record<string, number>;
    for (const [k, v] of Object.entries(sc)) {
      if (!criterionTotals[k]) criterionTotals[k] = { sum: 0, n: 0 };
      criterionTotals[k].sum += Number(v);
      criterionTotals[k].n += 1;
    }
    if (data.improvementSuggestion) suggestions.push(String(data.improvementSuggestion));
  }

  const criterionAverages: Record<string, number> = {};
  for (const [k, val] of Object.entries(criterionTotals)) {
    criterionAverages[k] = Number((val.sum / val.n).toFixed(2));
  }

  await db.collection('assessment_results').doc(`${campaignId}_${projectId}`).set({
    resultId: `${campaignId}_${projectId}`,
    campaignId,
    projectId,
    collegeId,
    evaluationCount: count,
    minEvaluationsRequired: minRequired,
    thresholdMet,
    // Hide exact averages and free-text suggestions from students until k-anonymity threshold is met
    averageOverallScore: thresholdMet ? Number((totalOverall / count).toFixed(2)) : 0,
    criterionAverages: thresholdMet ? criterionAverages : {},
    improvementSuggestions: thresholdMet ? suggestions.slice(0, 12) : [],
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  await logProjectActivity(
    projectId,
    collegeId,
    'PEER_EVALUATION_RECORDED',
    `Confidential peer evaluation recorded (${count}/${minRequired} minimum)`,
    'CONFIDENTIAL',
    'SYSTEM',
    { thresholdMet },
  );

  return { evaluationId: opaqueEvalId, thresholdMet, evaluationCount: count };
});

/**
 * 7. Faculty-Only Individual Peer Evaluation Reader (strictly assigned supervisors)
 */
export const getIndividualPeerEvaluationsForFaculty = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireAuth(request);
  const campaignId = String(request.data?.campaignId ?? '').trim();
  const projectId = String(request.data?.projectId ?? '').trim();
  const projSnap = await db.collection('projects').doc(projectId).get();
  if (!projSnap.exists) throw new HttpsError('not-found', 'Project not found.');
  const collegeId = String(projSnap.data()?.collegeId);

  await requireAssignedFaculty(auth.uid, projectId, collegeId);

  const evalsSnap = await db.collection('peer_assessments')
    .where('campaignId', '==', campaignId)
    .where('projectId', '==', projectId)
    .where('valid', '==', true)
    .get();

  await logProjectActivity(
    projectId,
    collegeId,
    'FACULTY_VIEWED_PEER_EVALUATIONS',
    'Assigned faculty reviewed individual confidential evaluations',
    auth.uid,
    'FACULTY',
    { campaignId, count: evalsSnap.size },
  );

  return {
    count: evalsSnap.size,
    evaluations: evalsSnap.docs.map((d) => ({
      evaluationId: d.id,
      overallScore: d.data()?.overallScore ?? 0,
      criterionScores: d.data()?.criterionScores ?? {},
      writtenFeedback: d.data()?.writtenFeedback ?? '',
      improvementSuggestion: d.data()?.improvementSuggestion ?? '',
      submittedBucketMs: d.data()?.submittedBucketMs ?? 0,
    })),
  };
});
