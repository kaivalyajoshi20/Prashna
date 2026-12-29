/**
 * Trusted server-side CLI script to grant or revoke PRASHNA's single platform-wide
 * super administrator role (`platformAdmin` custom claim + locked `/admins/{uid}` record).
 *
 * Run locally with Application Default Credentials — NEVER embed service account keys in repo:
 *   GOOGLE_APPLICATION_CREDENTIALS=/path/to/service-account.json \
 *   node bootstrap-super-admin.mjs <TARGET_FIREBASE_UID> grant|revoke
 */
import admin from 'firebase-admin';

const [, , targetUid, action = 'grant'] = process.argv;

if (!targetUid || !['grant', 'revoke'].includes(action)) {
  console.error('Usage: node bootstrap-super-admin.mjs <FIREBASE_UID> <grant|revoke>');
  process.exit(1);
}

admin.initializeApp();
const db = admin.firestore();

async function run() {
  const user = await admin.auth().getUser(targetUid);
  if (!user.emailVerified) {
    throw new Error('Refusing to grant platformAdmin to an unverified Google account.');
  }

  const existingClaims = user.customClaims ?? {};
  const isGrant = action === 'grant';

  await admin.auth().setCustomUserClaims(targetUid, {
    ...existingClaims,
    platformAdmin: isGrant,
  });

  if (isGrant) {
    await db.collection('admins').doc(targetUid).set({
      uid: targetUid,
      role: 'PLATFORM_SUPER_ADMIN',
      active: true,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  } else {
    await db.collection('admins').doc(targetUid).set(
      { active: false, updatedAt: admin.firestore.FieldValue.serverTimestamp() },
      { merge: true },
    );
  }

  await db.collection('security_audit_logs').add({
    eventType: isGrant ? 'SUPER_ADMIN_GRANTED' : 'SUPER_ADMIN_REVOKED',
    actorUid: 'CLI_BOOTSTRAP',
    outcome: 'SUCCESS',
    collegeId: 'PLATFORM',
    targetId: targetUid,
    summary: `CLI ${action} for platformAdmin custom claim.`,
    createdAt: admin.firestore.FieldValue.serverTimestamp(),
  });

  console.log(`Successfully performed ${action} for UID: ${targetUid}`);
}

run().catch((err) => {
  console.error('Super admin bootstrap failed:', err.message);
  process.exit(1);
});
