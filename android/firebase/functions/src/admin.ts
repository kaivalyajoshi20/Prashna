import * as crypto from 'crypto';
import * as admin from 'firebase-admin';
import { HttpsError, onCall } from 'firebase-functions/v2/https';

const db = admin.firestore();

export type AccountStatus = 'ACTIVE' | 'RESTRICTED_READ_ONLY' | 'DEACTIVATED';
export type ModerationDecision = 'DISMISS' | 'WARN' | 'REMOVE_CONTENT' | 'RESTRICT_READ_ONLY';
export type NotificationCategory = 'AUTH' | 'COMMUNITY' | 'PROJECTS' | 'MODERATION' | 'SECURITY';

function requireVerifiedAuth(request: {
  auth?: { uid: string; token: { email_verified?: boolean; platformAdmin?: boolean } };
}) {
  if (!request.auth?.uid) {
    throw new HttpsError('unauthenticated', 'Sign in with Google before continuing.');
  }
  if (!request.auth.token.email_verified) {
    throw new HttpsError('permission-denied', 'Your Google email must be verified.');
  }
  return request.auth;
}

/**
 * Single platform-wide Super Admin gate.
 * Requires verified Google auth + either server-issued `platformAdmin` custom claim
 * OR an existing locked `/admins/{uid}` record. Clients can NEVER self-assign either.
 */
async function requireSuperAdmin(request: {
  auth?: { uid: string; token: { email_verified?: boolean; platformAdmin?: boolean } };
}) {
  const auth = requireVerifiedAuth(request);
  if (auth.token.platformAdmin === true) return auth;
  const adminSnap = await db.collection('admins').doc(auth.uid).get();
  if (!adminSnap.exists || adminSnap.data()?.active === false) {
    await logSecurityAudit('UNAUTHORIZED_ADMIN_ATTEMPT', auth.uid, 'DENIED', 'Blocked non-admin call to platform admin function.');
    throw new HttpsError('permission-denied', 'Platform super administrator privileges required.');
  }
  return auth;
}

/**
 * Enforces immediate read-only restriction mode for moderated accounts.
 */
export async function assertAccountCanWrite(uid: string): Promise<void> {
  const userSnap = await db.collection('users').doc(uid).get();
  const status = String(userSnap.data()?.accountStatus ?? 'ACTIVE') as AccountStatus;
  if (status === 'RESTRICTED_READ_ONLY') {
    throw new HttpsError(
      'permission-denied',
      'Your account is in read-only restriction mode. Write actions are disabled until administrator reinstatement.',
    );
  }
  if (status === 'DEACTIVATED') {
    throw new HttpsError('permission-denied', 'Your account has been deactivated by an administrator.');
  }
}

async function logSecurityAudit(
  eventType: string,
  actorUid: string,
  outcome: 'SUCCESS' | 'DENIED',
  summary: string,
  collegeId = 'PLATFORM',
  targetId = '',
): Promise<string> {
  const logRef = db.collection('security_audit_logs').doc();
  await logRef.set({
    logId: logRef.id,
    eventType,
    actorUid,
    outcome,
    collegeId,
    targetId,
    summary: summary.slice(0, 500),
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return logRef.id;
}

async function sendDeduplicatedNotification(params: {
  recipientUid: string;
  collegeId: string;
  category: NotificationCategory;
  type: string;
  title: string;
  body: string;
  deepLinkRoute: string;
  dedupeKey: string;
}): Promise<boolean> {
  const notificationId = crypto.createHash('sha256').update(`${params.recipientUid}:${params.dedupeKey}`).digest('hex').slice(0, 40);
  const ref = db.collection('notifications').doc(notificationId);
  const existing = await ref.get();
  if (existing.exists) return false; // Deduplicated

  await ref.set({
    notificationId,
    recipientUid: params.recipientUid,
    collegeId: params.collegeId,
    category: params.category,
    type: params.type,
    title: params.title.slice(0, 120),
    body: params.body.slice(0, 240),
    deepLinkRoute: params.deepLinkRoute,
    isRead: false,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  // Optional FCM push dispatch (only if user has stored a valid FCM token)
  try {
    const pii = await db.collection('users').doc(params.recipientUid).collection('private').doc('info').get();
    const fcmToken = pii.data()?.fcmToken;
    if (typeof fcmToken === 'string' && fcmToken.length > 20) {
      await admin.messaging().send({
        token: fcmToken,
        notification: { title: params.title, body: params.body },
        data: { deepLinkRoute: params.deepLinkRoute, category: params.category, type: params.type },
      });
    }
  } catch {
    // Non-fatal: in-app notification already persisted reliably
  }
  return true;
}

/**
 * 1. Create or update a college record (Super Admin only).
 */
export const upsertCollege = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = await requireSuperAdmin(request);
  const collegeId = String(request.data?.collegeId ?? '').trim().toLowerCase().replace(/[^a-z0-9_-]/g, '');
  const code = String(request.data?.code ?? '').trim().toUpperCase().slice(0, 32);
  const name = String(request.data?.name ?? '').trim().slice(0, 120);
  const city = String(request.data?.city ?? '').trim().slice(0, 80);
  const active = Boolean(request.data?.active ?? true);

  if (collegeId.length < 2 || code.length < 2 || name.length < 3) {
    throw new HttpsError('invalid-argument', 'Provide valid collegeId, code, and name.');
  }

  await db.collection('colleges').doc(collegeId).set(
    {
      collegeId,
      code,
      name,
      city,
      state: String(request.data?.state ?? '').trim().slice(0, 80),
      active,
      requiresFacultyApproval: Boolean(request.data?.requiresFacultyApproval ?? true),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );

  await logSecurityAudit('COLLEGE_UPDATED', auth.uid, 'SUCCESS', `Upserted college ${code} (${name}) active=${active}`, collegeId, collegeId);
  return { collegeId, active };
});

/**
 * 2. Add or update an approved college email domain (Super Admin only).
 */
export const upsertCollegeDomain = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = await requireSuperAdmin(request);
  const domain = String(request.data?.domain ?? '').trim().toLowerCase();
  const collegeId = String(request.data?.collegeId ?? '').trim().toLowerCase();
  const institutionName = String(request.data?.institutionName ?? '').trim().slice(0, 120);
  const active = Boolean(request.data?.active ?? true);

  if (!/^[a-z0-9.-]+\.[a-z]{2,}$/.test(domain) || collegeId.length < 2) {
    throw new HttpsError('invalid-argument', 'Enter a valid institutional domain and collegeId.');
  }

  const collegeSnap = await db.collection('colleges').doc(collegeId).get();
  if (!collegeSnap.exists) {
    throw new HttpsError('not-found', 'Referenced college does not exist.');
  }

  const domainId = domain.replace(/\./g, '_');
  await db.collection('college_domains').doc(domainId).set(
    {
      domain,
      collegeId,
      institutionName: institutionName || String(collegeSnap.data()?.name ?? collegeId),
      requiresFacultyAllowlist: Boolean(request.data?.requiresFacultyAllowlist ?? true),
      active,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );

  await logSecurityAudit('DOMAIN_UPDATED', auth.uid, 'SUCCESS', `Updated approved domain ${domain} -> ${collegeId} active=${active}`, collegeId, domainId);
  return { domainId, domain, active };
});

/**
 * 3. Manage departments and courses (Super Admin only).
 */
export const upsertDepartmentOrCourse = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = await requireSuperAdmin(request);
  const kind = String(request.data?.kind ?? '').toUpperCase();
  const collegeId = String(request.data?.collegeId ?? '').trim().toLowerCase();
  const code = String(request.data?.code ?? '').trim().toUpperCase().slice(0, 24);
  const name = String(request.data?.name ?? '').trim().slice(0, 120);
  const active = Boolean(request.data?.active ?? true);

  if (!['DEPARTMENT', 'COURSE'].includes(kind) || collegeId.length < 2 || name.length < 2) {
    throw new HttpsError('invalid-argument', 'Specify DEPARTMENT or COURSE with valid collegeId and name.');
  }

  if (kind === 'DEPARTMENT') {
    const departmentId = String(request.data?.id ?? `${collegeId}_${code.toLowerCase()}`).replace(/[^a-z0-9_-]/g, '');
    await db.collection('departments').doc(departmentId).set(
      { departmentId, collegeId, code, name, active, updatedAt: admin.firestore.FieldValue.serverTimestamp() },
      { merge: true },
    );
    await logSecurityAudit('DEPARTMENT_UPDATED', auth.uid, 'SUCCESS', `Upserted department ${departmentId}`, collegeId, departmentId);
    return { id: departmentId, kind };
  }

  const departmentId = String(request.data?.departmentId ?? '').trim();
  const courseId = String(request.data?.id ?? `${departmentId}_${code.toLowerCase()}`).replace(/[^a-z0-9_-]/g, '');
  await db.collection('courses').doc(courseId).set(
    {
      courseId,
      collegeId,
      departmentId,
      code,
      name,
      durationYears: Math.min(Math.max(Number(request.data?.durationYears ?? 4), 1), 6),
      active,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );
  await logSecurityAudit('COURSE_UPDATED', auth.uid, 'SUCCESS', `Upserted course ${courseId}`, collegeId, courseId);
  return { id: courseId, kind };
});

/**
 * 4. Set user account restriction/status (Immediate Read-Only Restriction Mode).
 */
export const setUserAccountStatus = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = await requireSuperAdmin(request);
  const targetUid = String(request.data?.targetUid ?? '').trim();
  const status = String(request.data?.status ?? '').trim() as AccountStatus;
  const reason = String(request.data?.reason ?? '').trim().slice(0, 400);

  if (!targetUid || !['ACTIVE', 'RESTRICTED_READ_ONLY', 'DEACTIVATED'].includes(status)) {
    throw new HttpsError('invalid-argument', 'Provide a valid targetUid and account status.');
  }
  if (reason.length < 10) {
    throw new HttpsError('invalid-argument', 'Provide an audit justification of at least 10 characters.');
  }
  if (targetUid === auth.uid && status !== 'ACTIVE') {
    throw new HttpsError('failed-precondition', 'Super admin cannot restrict their own account.');
  }

  const userRef = db.collection('users').doc(targetUid);
  const userSnap = await userRef.get();
  if (!userSnap.exists) {
    throw new HttpsError('not-found', 'User account not found.');
  }
  const collegeId = String(userSnap.data()?.collegeId ?? 'PLATFORM');

  const batch = db.batch();
  batch.update(userRef, {
    accountStatus: status,
    restrictionReason: status === 'ACTIVE' ? '' : reason,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  const actionRef = db.collection('moderation_actions').doc();
  batch.set(actionRef, {
    actionId: actionRef.id,
    collegeId,
    targetType: 'USER',
    targetId: targetUid,
    decision: status === 'ACTIVE' ? 'REINSTATE' : status,
    reason,
    moderatorUid: auth.uid,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();

  await logSecurityAudit('ACCOUNT_STATUS_CHANGED', auth.uid, 'SUCCESS', `Set ${targetUid} to ${status}: ${reason}`, collegeId, targetUid);
  await sendDeduplicatedNotification({
    recipientUid: targetUid,
    collegeId,
    category: 'SECURITY',
    type: 'ACCOUNT_STATUS',
    title: status === 'ACTIVE' ? 'Account reinstated' : 'Account placed in read-only restriction',
    body: reason,
    deepLinkRoute: 'settings',
    dedupeKey: `acct_status_${status}_${actionRef.id}`,
  });

  return { targetUid, status, actionId: actionRef.id };
});

/**
 * 5. Review reported content & record immutable moderation decision (Super Admin only).
 */
export const moderateReportedContent = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = await requireSuperAdmin(request);
  const reportId = String(request.data?.reportId ?? '').trim();
  const decision = String(request.data?.decision ?? '').trim() as ModerationDecision;
  const reason = String(request.data?.reason ?? '').trim().slice(0, 400);

  if (!reportId || !['DISMISS', 'WARN', 'REMOVE_CONTENT', 'RESTRICT_READ_ONLY'].includes(decision)) {
    throw new HttpsError('invalid-argument', 'Provide reportId and a valid moderation decision.');
  }
  if (reason.length < 10) {
    throw new HttpsError('invalid-argument', 'Provide a moderation justification (minimum 10 characters).');
  }

  const reportRef = db.collection('reports').doc(reportId);
  const reportSnap = await reportRef.get();
  if (!reportSnap.exists) {
    throw new HttpsError('not-found', 'Report not found.');
  }

  const report = reportSnap.data()!;
  const collegeId = String(report.collegeId ?? 'PLATFORM');
  const targetType = String(report.targetType ?? '');
  const targetId = String(report.targetId ?? '');
  const batch = db.batch();

  batch.update(reportRef, {
    status: decision === 'DISMISS' ? 'DISMISSED' : 'ACTIONED',
    resolutionNotes: reason,
    reviewedByAdminUid: auth.uid,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  if (decision === 'REMOVE_CONTENT' && targetId) {
    const col = targetType === 'QUESTION' ? 'questions' : targetType === 'ANSWER' ? 'answers' : targetType === 'COMMENT' ? 'comments' : '';
    if (col) {
      batch.set(db.collection(col).doc(targetId), { status: 'REMOVED_BY_MODERATION', updatedAt: admin.firestore.FieldValue.serverTimestamp() }, { merge: true });
    }
  }

  const actionRef = db.collection('moderation_actions').doc();
  batch.set(actionRef, {
    actionId: actionRef.id,
    reportId,
    collegeId,
    targetType,
    targetId,
    decision,
    reason,
    moderatorUid: auth.uid,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();

  // If RESTRICT_READ_ONLY requested on an anonymous Q&A item, resolve author via server-only mapping
  if (decision === 'RESTRICT_READ_ONLY' && targetType && targetId) {
    const mapSnap = await db.collection('confidential_author_mappings').doc(`${targetType}_${targetId}`).get();
    const authorUid = mapSnap.data()?.authorUid;
    if (typeof authorUid === 'string' && authorUid !== auth.uid) {
      await db.collection('users').doc(authorUid).set(
        {
          accountStatus: 'RESTRICTED_READ_ONLY',
          restrictionReason: reason,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true },
      );
      await sendDeduplicatedNotification({
        recipientUid: authorUid,
        collegeId,
        category: 'MODERATION',
        type: 'READ_ONLY_RESTRICTION',
        title: 'Account restricted to read-only',
        body: reason,
        deepLinkRoute: 'settings',
        dedupeKey: `mod_restrict_${actionRef.id}`,
      });
    }
  }

  await logSecurityAudit('MODERATION_DECISION', auth.uid, 'SUCCESS', `${decision} on ${targetType}/${targetId}: ${reason}`, collegeId, reportId);
  return { reportId, decision, actionId: actionRef.id };
});

/**
 * 6. Update platform-wide configuration (Super Admin only).
 */
export const updatePlatformSettings = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = await requireSuperAdmin(request);
  const maintenanceMode = Boolean(request.data?.maintenanceMode ?? false);
  const activeSemesterLabel = String(request.data?.activeSemesterLabel ?? 'Semester 2026-27 Odd').trim().slice(0, 60);
  const defaultMinPeerEvaluations = Math.min(Math.max(Number(request.data?.defaultMinPeerEvaluations ?? 3), 2), 10);
  const maxEvidenceUploadMb = Math.min(Math.max(Number(request.data?.maxEvidenceUploadMb ?? 25), 5), 50);

  await db.collection('platform_settings').doc('global').set(
    {
      maintenanceMode,
      activeSemesterLabel,
      defaultMinPeerEvaluations,
      maxEvidenceUploadMb,
      updatedByAdminUid: auth.uid,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    },
    { merge: true },
  );

  await logSecurityAudit(
    'PLATFORM_SETTINGS_UPDATED',
    auth.uid,
    'SUCCESS',
    `maintenance=${maintenanceMode}, term=${activeSemesterLabel}, k=${defaultMinPeerEvaluations}, maxUpload=${maxEvidenceUploadMb}MB`,
  );
  return { maintenanceMode, activeSemesterLabel, defaultMinPeerEvaluations, maxEvidenceUploadMb };
});

/**
 * 7. Global College-Scoped Search across Questions, Answers, Subjects, Departments & Projects.
 */
export const globalCampusSearch = onCall({ region: 'asia-south1' }, async (request) => {
  const auth = requireVerifiedAuth(request);
  const rawQuery = String(request.data?.query ?? '').trim().toLowerCase();
  const scope = String(request.data?.scope ?? 'ALL').toUpperCase();
  const limit = Math.min(Math.max(Number(request.data?.limit ?? 15), 1), 30);

  const userSnap = await db.collection('users').doc(auth.uid).get();
  const collegeId = String(userSnap.data()?.collegeId ?? '');
  if (!collegeId) {
    throw new HttpsError('failed-precondition', 'Complete college verification before searching.');
  }

  const membershipSnap = await db.collection('memberships').doc(`${auth.uid}_${collegeId}`).get();
  if (!membershipSnap.exists || membershipSnap.data()?.status !== 'ACTIVE') {
    throw new HttpsError('permission-denied', 'Active college membership required for search.');
  }

  const token = rawQuery.split(/[^a-z0-9]+/).find((t) => t.length >= 2) ?? '';
  const results: Array<{ id: string; type: string; title: string; subtitle: string; route: string }> = [];

  if ((scope === 'ALL' || scope === 'QUESTIONS' || scope === 'SUBJECTS') && token) {
    const qSnap = await db
      .collection('questions')
      .where('collegeId', '==', collegeId)
      .where('status', '==', 'PUBLISHED')
      .where('searchTokens', 'array-contains', token)
      .limit(limit)
      .get();
    qSnap.forEach((doc) => {
      const d = doc.data();
      results.push({
        id: doc.id,
        type: 'QUESTION',
        title: String(d.title ?? ''),
        subtitle: `${String(d.subject ?? '')} · ${String(d.anonymousAlias ?? 'Anonymous')}`,
        route: `question_detail/${doc.id}`,
      });
    });
  }

  if (scope === 'ALL' || scope === 'DEPARTMENTS') {
    const dSnap = await db
      .collection('departments')
      .where('collegeId', '==', collegeId)
      .where('active', '==', true)
      .limit(20)
      .get();
    dSnap.forEach((doc) => {
      const d = doc.data();
      const name = String(d.name ?? '');
      if (!rawQuery || name.toLowerCase().includes(rawQuery) || String(d.code ?? '').toLowerCase().includes(rawQuery)) {
        results.push({
          id: doc.id,
          type: 'DEPARTMENT',
          title: name,
          subtitle: `Department · ${String(d.code ?? '')}`,
          route: 'department_feed',
        });
      }
    });
  }

  if (scope === 'ALL' || scope === 'PROJECTS') {
    const pSnap = await db
      .collection('projects')
      .where('collegeId', '==', collegeId)
      .where('memberUids', 'array-contains', auth.uid)
      .limit(20)
      .get();
    pSnap.forEach((doc) => {
      const d = doc.data();
      const title = String(d.title ?? '');
      if (!rawQuery || title.toLowerCase().includes(rawQuery) || String(d.subject ?? '').toLowerCase().includes(rawQuery)) {
        results.push({
          id: doc.id,
          type: 'PROJECT',
          title,
          subtitle: `${String(d.subject ?? '')} · ${String(d.latestApprovalStatus ?? 'DRAFT')}`,
          route: `project_details/${doc.id}`,
        });
      }
    });
  }

  return { collegeId, query: rawQuery, count: results.length, items: results.slice(0, limit) };
});
