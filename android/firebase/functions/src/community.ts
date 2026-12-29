import * as crypto from 'crypto';
import * as admin from 'firebase-admin';
import { HttpsError, onCall } from 'firebase-functions/v2/https';

const db = admin.firestore();

// Secret used solely server-side to derive consistent, non-reversible anonymous identities per college.
// Set PRASHNA_ANON_SECRET in Firebase Secret Manager before production deploy.
const ANON_SECRET = process.env.PRASHNA_ANON_SECRET || crypto.randomBytes(32).toString('hex');

const ADJECTIVES = [
  'Cobalt', 'Quiet', 'Steady', 'Bright', 'Amber', 'Curious',
  'Focused', 'Silver', 'Calm', 'Lucid', 'Crisp', 'Cedar',
];
const NOUNS = [
  'Scholar', 'Owl', 'Compass', 'Beacon', 'Quill', 'Vector',
  'Prism', 'Bridge', 'Atlas', 'Cipher', 'Notebook', 'Harbor',
];
const BADGE_PALETTE = ['INDIGO', 'AMBER', 'SLATE', 'TEAL', 'PLUM'];

const PROFANITY_BLOCKLIST = [
  'kill yourself', 'doxx', 'harass', 'spamlink', 'free crypto',
];

const ALLOWED_ATTACHMENT_MIMES = new Set([
  'application/pdf',
  'image/png',
  'image/jpeg',
  'image/webp',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  'application/vnd.openxmlformats-officedocument.presentationml.presentation',
]);

const VALID_DISCLOSURE_CATEGORIES = new Set([
  'ACADEMIC_INTEGRITY',
  'SAFETY_CONCERN',
  'HARASSMENT_REPORT',
  'WELLBEING_CHECK',
  'ADMINISTRATIVE_AUDIT',
]);

const VALID_REPORT_CATEGORIES = new Set([
  'SPAM',
  'HARASSMENT',
  'ABUSIVE_CONTENT',
  'MISINFORMATION',
  'PRIVACY_LEAK',
  'MALICIOUS_ATTACHMENT',
  'OTHER',
]);

function requireVerifiedAuth(request: { auth?: { uid: string; token: { email_verified?: boolean; email?: string } } }) {
  if (!request.auth?.uid) {
    throw new HttpsError('unauthenticated', 'Sign in with Google before continuing.');
  }
  if (!request.auth.token.email_verified) {
    throw new HttpsError('permission-denied', 'Your Google account email must be verified.');
  }
  return request.auth;
}

async function requireActiveCollegeMember(uid: string, collegeId: string) {
  if (!collegeId || !/^[a-zA-Z0-9_-]{1,128}$/.test(collegeId)) {
    throw new HttpsError('invalid-argument', 'A valid college ID is required.');
  }
  const [userSnap, membershipSnap] = await Promise.all([
    db.collection('users').doc(uid).get(),
    db.collection('memberships').doc(`${uid}_${collegeId}`).get(),
  ]);
  if (!userSnap.exists || userSnap.data()?.verificationStatus !== 'VERIFIED') {
    throw new HttpsError('failed-precondition', 'Verify your college email before accessing the community.');
  }
  if (!membershipSnap.exists || membershipSnap.data()?.status !== 'ACTIVE') {
    throw new HttpsError('permission-denied', 'You do not have active membership in this college community.');
  }
  return {
    user: userSnap.data()!,
    membership: membershipSnap.data()!,
    isAuthorizedFaculty:
      userSnap.data()?.accountType === 'FACULTY' &&
      userSnap.data()?.facultyApproved === true &&
      membershipSnap.data()?.role === 'FACULTY',
  };
}

function assertCleanText(text: string, fieldName: string, minLen: number, maxLen: number): string {
  const cleaned = text.trim();
  if (cleaned.length < minLen || cleaned.length > maxLen) {
    throw new HttpsError('invalid-argument', `${fieldName} must be between ${minLen} and ${maxLen} characters.`);
  }
  const lower = cleaned.toLowerCase();
  for (const banned of PROFANITY_BLOCKLIST) {
    if (lower.includes(banned)) {
      throw new HttpsError('invalid-argument', `${fieldName} contains disallowed or abusive language.`);
    }
  }
  return cleaned;
}

function validateAttachments(raw: unknown, collegeId: string): Array<{
  attachmentId: string;
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  storagePath: string;
  downloadUrl: string;
}> {
  if (!Array.isArray(raw)) return [];
  if (raw.length > 5) {
    throw new HttpsError('invalid-argument', 'You may attach at most 5 files per post.');
  }
  const expectedPrefix = `qa-attachments/${collegeId}/`;
  return raw.map((item) => {
    const obj = item as Record<string, unknown>;
    const fileName = String(obj?.fileName ?? '').trim().slice(0, 128);
    const mimeType = String(obj?.mimeType ?? '').trim().toLowerCase();
    const sizeBytes = Number(obj?.sizeBytes ?? 0);
    const storagePath = String(obj?.storagePath ?? '').trim().slice(0, 320);
    const downloadUrl = String(obj?.downloadUrl ?? '').trim().slice(0, 512);
    if (!fileName || !/^[a-zA-Z0-9._-]+$/.test(fileName) || fileName.includes('..')) {
      throw new HttpsError('invalid-argument', `Invalid attachment filename: ${fileName}`);
    }
    if (!ALLOWED_ATTACHMENT_MIMES.has(mimeType)) {
      throw new HttpsError('invalid-argument', `File type not permitted: ${mimeType}`);
    }
    if (!Number.isFinite(sizeBytes) || sizeBytes <= 0 || sizeBytes > 15 * 1024 * 1024) {
      throw new HttpsError('invalid-argument', 'Attachments must be between 1 byte and 15 MB.');
    }
    if (!storagePath.startsWith(expectedPrefix) || storagePath.includes('..')) {
      throw new HttpsError('permission-denied', 'Attachment storage path must stay inside your college bucket.');
    }
    if (downloadUrl && !downloadUrl.startsWith('https://')) {
      throw new HttpsError('invalid-argument', 'Attachment URL must use HTTPS.');
    }
    return {
      attachmentId: crypto.randomUUID(),
      fileName,
      mimeType,
      sizeBytes,
      storagePath,
      downloadUrl,
    };
  });
}

function buildSearchTokens(title: string, body: string, subject: string, tags: string[], departmentName: string): string[] {
  const raw = `${title} ${body} ${subject} ${tags.join(' ')} ${departmentName}`.toLowerCase();
  const tokens = raw
    .split(/[^a-z0-9]+/)
    .filter((tok) => tok.length >= 2 && tok.length <= 28);
  return Array.from(new Set(tokens)).slice(0, 60);
}

function deriveAnonymousAlias(uid: string, collegeId: string) {
  const digest = crypto
    .createHmac('sha256', ANON_SECRET)
    .update(`${collegeId}::${uid}`)
    .digest();
  const adj = ADJECTIVES[digest[0] % ADJECTIVES.length];
  const noun = NOUNS[digest[1] % NOUNS.length];
  const tagNum = ((digest[2] << 8) | digest[3]) % 9000 + 1000;
  const badgeColor = BADGE_PALETTE[digest[4] % BADGE_PALETTE.length];
  const handle = `${adj.toLowerCase()}-${noun.toLowerCase()}-${tagNum}`;
  return {
    alias: `${adj} ${noun} #${tagNum}`,
    handle,
    badgeColor,
    identityKeyHash: crypto.createHash('sha256').update(`${collegeId}:${uid}`).digest('hex'),
  };
}

async function getOrCreateAnonIdentity(uid: string, collegeId: string) {
  const id = `${uid}_${collegeId}`;
  const ref = db.collection('anonymous_identities').doc(id);
  const snap = await ref.get();
  if (snap.exists) {
    const d = snap.data()!;
    return {
      alias: String(d.alias),
      handle: String(d.handle),
      badgeColor: String(d.badgeColor),
    };
  }
  const derived = deriveAnonymousAlias(uid, collegeId);
  await ref.set({
    identityId: id,
    uid,
    collegeId,
    alias: derived.alias,
    handle: derived.handle,
    badgeColor: derived.badgeColor,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return {
    alias: derived.alias,
    handle: derived.handle,
    badgeColor: derived.badgeColor,
  };
}

async function dispatchUserNotification(
  recipientUid: string,
  collegeId: string,
  type: 'NEW_ANSWER' | 'COMMENT_REPLY' | 'HELPFUL_ANSWER' | 'ACCEPTED_ANSWER' | 'ACADEMIC_DISCUSSION' | 'MODERATION_ALERT',
  title: string,
  body: string,
  questionId: string,
  prefKey: 'newAnswers' | 'commentReplies' | 'helpfulMarks' | 'acceptedAnswers' | 'discussionUpdates',
) {
  const prefSnap = await db.collection('user_notification_preferences').doc(recipientUid).get();
  const prefs = prefSnap.exists ? prefSnap.data() : null;
  if (prefs && prefs[prefKey] === false) {
    return;
  }

  const notifRef = db.collection('notifications').doc();
  await notifRef.set({
    notificationId: notifRef.id,
    recipientUid,
    collegeId,
    type,
    title: title.slice(0, 120),
    body: body.slice(0, 240),
    questionId,
    isRead: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  // Deliver FCM push when a device token is registered (best-effort)
  const piiSnap = await db.collection('users').doc(recipientUid).collection('private').doc('info').get();
  const token = piiSnap.data()?.fcmToken;
  if (typeof token === 'string' && token.length > 10) {
    await admin.messaging().send({
      token,
      notification: { title: title.slice(0, 80), body: body.slice(0, 160) },
      data: { type, questionId, collegeId },
    }).catch(() => {
      // Stale token cleanup intentionally deferred
    });
  }
}

/**
 * 1. Fetch caller's consistent anonymous identity inside their verified college
 */
export const getMyAnonymousIdentity = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const collegeId = String(request.data?.collegeId ?? '').trim();
  await requireActiveCollegeMember(auth.uid, collegeId);
  return getOrCreateAnonIdentity(auth.uid, collegeId);
});

/**
 * 2. Publish Anonymous Question
 * - NEVER stores real authorUid in `questions`.
 * - Stores author link strictly inside server-only `confidential_author_mappings`.
 */
export const publishQuestion = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const collegeId = String(request.data?.collegeId ?? '').trim();
  await requireActiveCollegeMember(auth.uid, collegeId);

  const title = assertCleanText(String(request.data?.title ?? ''), 'Title', 10, 180);
  const body = assertCleanText(String(request.data?.body ?? ''), 'Description', 20, 6000);
  const subject = assertCleanText(String(request.data?.subject ?? ''), 'Subject', 2, 80);
  const departmentId = String(request.data?.departmentId ?? '').trim();
  const rawTags = Array.isArray(request.data?.tags) ? request.data.tags : [];
  const tags = Array.from(
    new Set(
      rawTags
        .map((t: unknown) => String(t).trim().toLowerCase().replace(/[^a-z0-9\-]/g, ''))
        .filter((t: string) => t.length >= 2 && t.length <= 24),
    ),
  ).slice(0, 6);

  const deptSnap = await db.collection('departments').doc(departmentId).get();
  if (!deptSnap.exists || deptSnap.data()?.collegeId !== collegeId) {
    throw new HttpsError('permission-denied', 'Department must belong to your verified college.');
  }
  const departmentName = String(deptSnap.data()?.name ?? '');
  const attachments = validateAttachments(request.data?.attachments, collegeId);
  const anon = await getOrCreateAnonIdentity(auth.uid, collegeId);
  const searchTokens = buildSearchTokens(title, body, subject, tags, departmentName);

  const questionRef = db.collection('questions').doc();
  const questionId = questionRef.id;
  const mappingId = `question_${questionId}`;
  const draftIdToDelete = typeof request.data?.draftId === 'string' ? request.data.draftId.trim() : '';

  const batch = db.batch();
  // Public-safe anonymous question document — ZERO authorUid or PII
  batch.set(questionRef, {
    questionId,
    collegeId,
    departmentId,
    departmentName,
    subject,
    title,
    body,
    tags,
    searchTokens,
    attachments,
    anonymousAlias: anon.alias,
    anonymousHandle: anon.handle,
    anonymousBadgeColor: anon.badgeColor,
    answerCount: 0,
    commentCount: 0,
    helpfulCount: 0,
    upvoteCount: 0,
    viewCount: 0,
    trendingScore: 1,
    hasAcceptedAnswer: false,
    reportCount: 0,
    status: 'PUBLISHED',
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  // Server-only confidential mapping
  batch.set(db.collection('confidential_author_mappings').doc(mappingId), {
    mappingId,
    targetType: 'QUESTION',
    targetId: questionId,
    collegeId,
    departmentId,
    authorUid: auth.uid,
    anonymousAlias: anon.alias,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  // Owner-only authored index so client can show Edit/Delete without exposing authorUid publicly
  batch.set(db.collection('users').doc(auth.uid).collection('authored_items').doc(mappingId), {
    targetType: 'QUESTION',
    targetId: questionId,
    collegeId,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  if (draftIdToDelete && /^[a-zA-Z0-9_-]{1,128}$/.test(draftIdToDelete)) {
    const draftRef = db.collection('question_drafts').doc(draftIdToDelete);
    const draftSnap = await draftRef.get();
    if (draftSnap.exists && draftSnap.data()?.ownerUid === auth.uid) {
      batch.delete(draftRef);
    }
  }

  await batch.commit();
  return {
    questionId,
    anonymousAlias: anon.alias,
    anonymousHandle: anon.handle,
    status: 'PUBLISHED',
  };
});

/**
 * 3. Update Own Anonymous Question (ownership verified via confidential_author_mappings)
 */
export const updateQuestion = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const questionId = String(request.data?.questionId ?? '').trim();
  const mappingSnap = await db.collection('confidential_author_mappings').doc(`question_${questionId}`).get();
  if (!mappingSnap.exists) {
    throw new HttpsError('not-found', 'Question not found.');
  }
  if (mappingSnap.data()?.authorUid !== auth.uid) {
    throw new HttpsError('permission-denied', 'You can only edit your own questions.');
  }

  const collegeId = String(mappingSnap.data()?.collegeId);
  await requireActiveCollegeMember(auth.uid, collegeId);

  const title = assertCleanText(String(request.data?.title ?? ''), 'Title', 10, 180);
  const body = assertCleanText(String(request.data?.body ?? ''), 'Description', 20, 6000);
  const subject = assertCleanText(String(request.data?.subject ?? ''), 'Subject', 2, 80);
  const qSnap = await db.collection('questions').doc(questionId).get();
  const deptName = String(qSnap.data()?.departmentName ?? '');
  const rawTags = Array.isArray(request.data?.tags) ? request.data.tags : (qSnap.data()?.tags ?? []);
  const tags = Array.from(
    new Set(
      rawTags
        .map((t: unknown) => String(t).trim().toLowerCase().replace(/[^a-z0-9\-]/g, ''))
        .filter((t: string) => t.length >= 2 && t.length <= 24),
    ),
  ).slice(0, 6);

  await db.collection('questions').doc(questionId).update({
    title,
    body,
    subject,
    tags,
    searchTokens: buildSearchTokens(title, body, subject, tags, deptName),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { questionId, status: 'UPDATED' };
});

/**
 * 4. Delete Own Anonymous Question (soft delete preserves audit integrity)
 */
export const deleteQuestion = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const questionId = String(request.data?.questionId ?? '').trim();
  const mappingSnap = await db.collection('confidential_author_mappings').doc(`question_${questionId}`).get();
  if (!mappingSnap.exists) {
    throw new HttpsError('not-found', 'Question not found.');
  }
  const collegeId = String(mappingSnap.data()?.collegeId);
  const member = await requireActiveCollegeMember(auth.uid, collegeId);
  const isOwner = mappingSnap.data()?.authorUid === auth.uid;
  if (!isOwner && !member.isAuthorizedFaculty) {
    throw new HttpsError('permission-denied', 'Only the question author or authorized faculty can remove this question.');
  }

  await db.collection('questions').doc(questionId).update({
    status: 'DELETED',
    title: '[Removed]',
    body: 'This question was removed by its author or a faculty moderator.',
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { questionId, status: 'DELETED' };
});

/**
 * 5. Post Anonymous Answer
 */
export const postAnswer = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const questionId = String(request.data?.questionId ?? '').trim();
  const qRef = db.collection('questions').doc(questionId);
  const qSnap = await qRef.get();
  if (!qSnap.exists || qSnap.data()?.status !== 'PUBLISHED') {
    throw new HttpsError('not-found', 'Question is unavailable.');
  }
  const collegeId = String(qSnap.data()?.collegeId);
  await requireActiveCollegeMember(auth.uid, collegeId);

  const body = assertCleanText(String(request.data?.body ?? ''), 'Answer', 15, 6000);
  const attachments = validateAttachments(request.data?.attachments, collegeId);
  const anon = await getOrCreateAnonIdentity(auth.uid, collegeId);

  const answerRef = db.collection('answers').doc();
  const answerId = answerRef.id;
  const mappingId = `answer_${answerId}`;

  const batch = db.batch();
  batch.set(answerRef, {
    answerId,
    questionId,
    collegeId,
    body,
    attachments,
    anonymousAlias: anon.alias,
    anonymousHandle: anon.handle,
    anonymousBadgeColor: anon.badgeColor,
    upvoteCount: 0,
    isHelpful: false,
    isAccepted: false,
    status: 'PUBLISHED',
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(db.collection('confidential_author_mappings').doc(mappingId), {
    mappingId,
    targetType: 'ANSWER',
    targetId: answerId,
    collegeId,
    questionId,
    authorUid: auth.uid,
    anonymousAlias: anon.alias,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(db.collection('users').doc(auth.uid).collection('authored_items').doc(mappingId), {
    targetType: 'ANSWER',
    targetId: answerId,
    collegeId,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(qRef, {
    answerCount: admin.firestore.FieldValue.increment(1),
    trendingScore: admin.firestore.FieldValue.increment(3),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();

  // Notify question author without revealing their UID to the answerer
  const qMapSnap = await db.collection('confidential_author_mappings').doc(`question_${questionId}`).get();
  const qAuthorUid = String(qMapSnap.data()?.authorUid ?? '');
  if (qAuthorUid && qAuthorUid !== auth.uid) {
    await dispatchUserNotification(
      qAuthorUid,
      collegeId,
      'NEW_ANSWER',
      'New anonymous answer received',
      `${anon.alias} answered: ${String(qSnap.data()?.title ?? '').slice(0, 80)}`,
      questionId,
      'newAnswers',
    );
  }

  return { answerId, anonymousAlias: anon.alias, status: 'PUBLISHED' };
});

/**
 * 6. Update / Delete Own Answer
 */
export const updateAnswer = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const answerId = String(request.data?.answerId ?? '').trim();
  const mappingSnap = await db.collection('confidential_author_mappings').doc(`answer_${answerId}`).get();
  if (!mappingSnap.exists || mappingSnap.data()?.authorUid !== auth.uid) {
    throw new HttpsError('permission-denied', 'You can only edit your own answers.');
  }
  const body = assertCleanText(String(request.data?.body ?? ''), 'Answer', 15, 6000);
  await db.collection('answers').doc(answerId).update({
    body,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { answerId, status: 'UPDATED' };
});

export const deleteAnswer = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const answerId = String(request.data?.answerId ?? '').trim();
  const mappingSnap = await db.collection('confidential_author_mappings').doc(`answer_${answerId}`).get();
  if (!mappingSnap.exists) throw new HttpsError('not-found', 'Answer not found.');
  const collegeId = String(mappingSnap.data()?.collegeId);
  const member = await requireActiveCollegeMember(auth.uid, collegeId);
  if (mappingSnap.data()?.authorUid !== auth.uid && !member.isAuthorizedFaculty) {
    throw new HttpsError('permission-denied', 'Not authorized to remove this answer.');
  }
  const questionId = String(mappingSnap.data()?.questionId ?? '');
  const batch = db.batch();
  batch.update(db.collection('answers').doc(answerId), {
    status: 'DELETED',
    body: 'This answer was removed.',
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  if (questionId) {
    batch.update(db.collection('questions').doc(questionId), {
      answerCount: admin.firestore.FieldValue.increment(-1),
    });
  }
  await batch.commit();
  return { answerId, status: 'DELETED' };
});

/**
 * 7. Mark Answer Helpful or Accepted (question author or authorized faculty only)
 */
export const markAnswerStatus = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const answerId = String(request.data?.answerId ?? '').trim();
  const action = String(request.data?.action ?? '').trim(); // HELPFUL | ACCEPTED
  if (!['HELPFUL', 'ACCEPTED'].includes(action)) {
    throw new HttpsError('invalid-argument', 'Action must be HELPFUL or ACCEPTED.');
  }

  const answerRef = db.collection('answers').doc(answerId);
  const answerSnap = await answerRef.get();
  if (!answerSnap.exists || answerSnap.data()?.status !== 'PUBLISHED') {
    throw new HttpsError('not-found', 'Answer not found.');
  }
  const collegeId = String(answerSnap.data()?.collegeId);
  const questionId = String(answerSnap.data()?.questionId);
  const member = await requireActiveCollegeMember(auth.uid, collegeId);

  const qMapSnap = await db.collection('confidential_author_mappings').doc(`question_${questionId}`).get();
  const isQuestionAuthor = qMapSnap.exists && qMapSnap.data()?.authorUid === auth.uid;
  if (!isQuestionAuthor && !member.isAuthorizedFaculty) {
    throw new HttpsError('permission-denied', 'Only the question author or authorized faculty can mark this answer.');
  }

  const batch = db.batch();
  if (action === 'HELPFUL' && !answerSnap.data()?.isHelpful) {
    batch.update(answerRef, { isHelpful: true, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
    batch.update(db.collection('questions').doc(questionId), {
      helpfulCount: admin.firestore.FieldValue.increment(1),
      trendingScore: admin.firestore.FieldValue.increment(2),
    });
  } else if (action === 'ACCEPTED' && !answerSnap.data()?.isAccepted) {
    batch.update(answerRef, { isAccepted: true, isHelpful: true, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
    batch.update(db.collection('questions').doc(questionId), {
      hasAcceptedAnswer: true,
      helpfulCount: admin.firestore.FieldValue.increment(answerSnap.data()?.isHelpful ? 0 : 1),
      trendingScore: admin.firestore.FieldValue.increment(4),
    });
  }
  await batch.commit();

  const aMapSnap = await db.collection('confidential_author_mappings').doc(`answer_${answerId}`).get();
  const answerAuthorUid = String(aMapSnap.data()?.authorUid ?? '');
  if (answerAuthorUid && answerAuthorUid !== auth.uid) {
    await dispatchUserNotification(
      answerAuthorUid,
      collegeId,
      action === 'ACCEPTED' ? 'ACCEPTED_ANSWER' : 'HELPFUL_ANSWER',
      action === 'ACCEPTED' ? 'Your answer was accepted' : 'Your answer was marked helpful',
      'Your contribution helped resolve a question in your college community.',
      questionId,
      action === 'ACCEPTED' ? 'acceptedAnswers' : 'helpfulMarks',
    );
  }

  return { answerId, action, status: 'UPDATED' };
});

/**
 * 8. Comments & Replies (Threaded discussions)
 */
export const postComment = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const questionId = String(request.data?.questionId ?? '').trim();
  const parentCommentId = request.data?.parentCommentId ? String(request.data.parentCommentId).trim() : null;
  const qRef = db.collection('questions').doc(questionId);
  const qSnap = await qRef.get();
  if (!qSnap.exists || qSnap.data()?.status !== 'PUBLISHED') {
    throw new HttpsError('not-found', 'Question not found.');
  }
  const collegeId = String(qSnap.data()?.collegeId);
  await requireActiveCollegeMember(auth.uid, collegeId);

  const body = assertCleanText(String(request.data?.body ?? ''), 'Comment', 2, 1200);
  const anon = await getOrCreateAnonIdentity(auth.uid, collegeId);
  const commentRef = db.collection('comments').doc();
  const commentId = commentRef.id;
  const mappingId = `comment_${commentId}`;

  const batch = db.batch();
  batch.set(commentRef, {
    commentId,
    questionId,
    collegeId,
    parentCommentId,
    body,
    anonymousAlias: anon.alias,
    anonymousHandle: anon.handle,
    status: 'PUBLISHED',
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(db.collection('confidential_author_mappings').doc(mappingId), {
    mappingId,
    targetType: 'COMMENT',
    targetId: commentId,
    collegeId,
    questionId,
    authorUid: auth.uid,
    anonymousAlias: anon.alias,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.set(db.collection('users').doc(auth.uid).collection('authored_items').doc(mappingId), {
    targetType: 'COMMENT',
    targetId: commentId,
    collegeId,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  batch.update(qRef, {
    commentCount: admin.firestore.FieldValue.increment(1),
    trendingScore: admin.firestore.FieldValue.increment(1),
  });
  await batch.commit();

  if (parentCommentId) {
    const parentMap = await db.collection('confidential_author_mappings').doc(`comment_${parentCommentId}`).get();
    const parentAuthorUid = String(parentMap.data()?.authorUid ?? '');
    if (parentAuthorUid && parentAuthorUid !== auth.uid) {
      await dispatchUserNotification(
        parentAuthorUid,
        collegeId,
        'COMMENT_REPLY',
        'New reply to your comment',
        `${anon.alias} replied in the discussion thread.`,
        questionId,
        'commentReplies',
      );
    }
  }

  return { commentId, anonymousAlias: anon.alias, status: 'PUBLISHED' };
});

export const updateComment = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const commentId = String(request.data?.commentId ?? '').trim();
  const mapSnap = await db.collection('confidential_author_mappings').doc(`comment_${commentId}`).get();
  if (!mapSnap.exists || mapSnap.data()?.authorUid !== auth.uid) {
    throw new HttpsError('permission-denied', 'You can only edit your own comments.');
  }
  const body = assertCleanText(String(request.data?.body ?? ''), 'Comment', 2, 1200);
  await db.collection('comments').doc(commentId).update({
    body,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { commentId, status: 'UPDATED' };
});

export const deleteComment = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const commentId = String(request.data?.commentId ?? '').trim();
  const mapSnap = await db.collection('confidential_author_mappings').doc(`comment_${commentId}`).get();
  if (!mapSnap.exists) throw new HttpsError('not-found', 'Comment not found.');
  const collegeId = String(mapSnap.data()?.collegeId);
  const member = await requireActiveCollegeMember(auth.uid, collegeId);
  if (mapSnap.data()?.authorUid !== auth.uid && !member.isAuthorizedFaculty) {
    throw new HttpsError('permission-denied', 'Not authorized to remove this comment.');
  }
  await db.collection('comments').doc(commentId).update({
    status: 'DELETED',
    body: '[Comment removed]',
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { commentId, status: 'DELETED' };
});

/**
 * 9. Atomic Upvote Toggle (Prevents duplicate votes & never exposes voter identities)
 */
export const toggleVote = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const targetType = String(request.data?.targetType ?? '').trim(); // ANSWER | QUESTION
  const targetId = String(request.data?.targetId ?? '').trim();
  if (!['ANSWER', 'QUESTION'].includes(targetType) || !targetId) {
    throw new HttpsError('invalid-argument', 'Valid targetType and targetId are required.');
  }
  const collectionName = targetType === 'ANSWER' ? 'answers' : 'questions';
  const targetRef = db.collection(collectionName).doc(targetId);
  const voteId = `${auth.uid}_${targetType}_${targetId}`;
  const voteRef = db.collection('votes').doc(voteId);

  const result = await db.runTransaction(async (tx) => {
    const [targetSnap, voteSnap] = await Promise.all([tx.get(targetRef), tx.get(voteRef)]);
    if (!targetSnap.exists || targetSnap.data()?.status !== 'PUBLISHED') {
      throw new HttpsError('not-found', 'Content not found.');
    }
    const collegeId = String(targetSnap.data()?.collegeId);
    const membershipSnap = await tx.get(db.collection('memberships').doc(`${auth.uid}_${collegeId}`));
    if (!membershipSnap.exists || membershipSnap.data()?.status !== 'ACTIVE') {
      throw new HttpsError('permission-denied', 'Cross-college voting is prohibited.');
    }

    if (voteSnap.exists) {
      tx.delete(voteRef);
      tx.update(targetRef, {
        upvoteCount: admin.firestore.FieldValue.increment(-1),
      });
      return { voted: false };
    }
    tx.set(voteRef, {
      voteId,
      uid: auth.uid,
      collegeId,
      targetType,
      targetId,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    tx.update(targetRef, {
      upvoteCount: admin.firestore.FieldValue.increment(1),
      ...(targetType === 'QUESTION' ? { trendingScore: admin.firestore.FieldValue.increment(2) } : {}),
    });
    return { voted: true };
  });

  return result;
});

/**
 * 10. Content Reporting (Spam, harassment, abusive content, malicious attachments)
 */
export const submitContentReport = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const targetType = String(request.data?.targetType ?? '').trim(); // QUESTION | ANSWER | COMMENT
  const targetId = String(request.data?.targetId ?? '').trim();
  const category = String(request.data?.category ?? '').trim();
  const details = String(request.data?.details ?? '').trim().slice(0, 500);
  const collegeId = String(request.data?.collegeId ?? '').trim();

  if (!['QUESTION', 'ANSWER', 'COMMENT'].includes(targetType) || !targetId) {
    throw new HttpsError('invalid-argument', 'Valid report target is required.');
  }
  if (!VALID_REPORT_CATEGORIES.has(category)) {
    throw new HttpsError('invalid-argument', 'Select a valid report category.');
  }
  await requireActiveCollegeMember(auth.uid, collegeId);

  const reportRef = db.collection('reports').doc();
  await reportRef.set({
    reportId: reportRef.id,
    collegeId,
    reporterUid: auth.uid,
    targetType,
    targetId,
    category,
    details,
    status: 'OPEN',
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  if (targetType === 'QUESTION') {
    await db.collection('questions').doc(targetId).update({
      reportCount: admin.firestore.FieldValue.increment(1),
    }).catch(() => undefined);
  }

  return { reportId: reportRef.id, status: 'OPEN' };
});

/**
 * 11. Audited Faculty Identity Disclosure (STRICT RBAC + mandatory justification + immutable audit log)
 * Students and unapproved faculty can NEVER invoke this endpoint successfully.
 */
export const discloseQuestionAuthor = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const targetType = String(request.data?.targetType ?? 'QUESTION').trim(); // QUESTION | ANSWER | COMMENT
  const targetId = String(request.data?.targetId ?? '').trim();
  const category = String(request.data?.reasonCategory ?? '').trim();
  const justification = String(request.data?.justification ?? '').trim();

  if (!['QUESTION', 'ANSWER', 'COMMENT'].includes(targetType) || !targetId) {
    throw new HttpsError('invalid-argument', 'Valid target is required.');
  }
  if (!VALID_DISCLOSURE_CATEGORIES.has(category)) {
    throw new HttpsError('invalid-argument', 'Select an authorized disclosure reason category.');
  }
  if (justification.length < 15 || justification.length > 500) {
    throw new HttpsError('invalid-argument', 'Provide a written justification between 15 and 500 characters.');
  }

  const mappingId = `${targetType.toLowerCase()}_${targetId}`;
  const mapSnap = await db.collection('confidential_author_mappings').doc(mappingId).get();
  if (!mapSnap.exists) {
    throw new HttpsError('not-found', 'Confidential identity mapping not found.');
  }
  const collegeId = String(mapSnap.data()?.collegeId);
  const member = await requireActiveCollegeMember(auth.uid, collegeId);
  if (!member.isAuthorizedFaculty) {
    throw new HttpsError(
      'permission-denied',
      'Only approved faculty within the same college can request audited identity disclosure.',
    );
  }

  const authorUid = String(mapSnap.data()?.authorUid);
  const [authorProfileSnap, authorPiiSnap] = await Promise.all([
    db.collection('users').doc(authorUid).get(),
    db.collection('users').doc(authorUid).collection('private').doc('info').get(),
  ]);

  const logRef = db.collection('identity_access_logs').doc();
  await logRef.set({
    logId: logRef.id,
    collegeId,
    targetType,
    targetId,
    anonymousAlias: String(mapSnap.data()?.anonymousAlias ?? ''),
    requestedByFacultyUid: auth.uid,
    requestedByFacultyName: String(member.user.fullName ?? ''),
    reasonCategory: category,
    justification,
    requestedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  return {
    auditLogId: logRef.id,
    targetType,
    targetId,
    anonymousAlias: String(mapSnap.data()?.anonymousAlias ?? ''),
    authorFullName: String(authorProfileSnap.data()?.fullName ?? 'Unknown'),
    authorCollegeEmail: String(authorPiiSnap.data()?.collegeEmail ?? ''),
    authorDepartment: String(authorProfileSnap.data()?.department ?? ''),
    authorAcademicYear: String(authorProfileSnap.data()?.academicYear ?? ''),
  };
});

/**
 * 12. View Counter Increment (authenticated same-college members only)
 */
export const recordQuestionView = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const questionId = String(request.data?.questionId ?? '').trim();
  const qRef = db.collection('questions').doc(questionId);
  const qSnap = await qRef.get();
  if (!qSnap.exists) return { counted: false };
  const collegeId = String(qSnap.data()?.collegeId);
  await requireActiveCollegeMember(auth.uid, collegeId);
  await qRef.update({
    viewCount: admin.firestore.FieldValue.increment(1),
  });
  return { counted: true };
});
