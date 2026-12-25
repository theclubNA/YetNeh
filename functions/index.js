'use strict';

const admin = require('firebase-admin');
const functions = require('firebase-functions');

admin.initializeApp();
const db = admin.firestore();
const messaging = admin.messaging();

const INVALID_TOKEN_CODES = new Set([
  'messaging/registration-token-not-registered',
  'messaging/invalid-registration-token',
  'messaging/invalid-argument',
]);

function isInvalidTokenError(error) {
  const code = (error && (error.code || (error.errorInfo && error.errorInfo.code))) || '';
  const message = (error && error.message) || '';
  return (
    INVALID_TOKEN_CODES.has(code) ||
    /UNREGISTERED|INVALID_ARGUMENT/i.test(code) ||
    /\bUNREGISTERED\b|\bINVALID_ARGUMENT\b/i.test(message)
  );
}

async function clearInvalidToken(uid, token) {
  if (!uid || !token) return;
  const ref = db.collection('users').doc(uid);
  try {
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (snap.exists && snap.data().fcmToken === token) {
        tx.update(ref, { fcmToken: admin.firestore.FieldValue.delete() });
      }
    });
    functions.logger.info('Cleared invalid FCM token', { uid });
  } catch (error) {
    functions.logger.warn('Could not clear invalid FCM token', {
      uid,
      error: error.message,
    });
  }
}

async function getFcmToken(uid) {
  if (!uid) return null;
  try {
    const snap = await db.collection('users').doc(uid).get();
    const token = snap.exists ? snap.data().fcmToken : null;
    return typeof token === 'string' && token.trim() !== '' ? token.trim() : null;
  } catch (error) {
    functions.logger.warn('Could not read FCM token', {
      uid,
      error: error.message,
    });
    return null;
  }
}

async function getGroupMembers(code) {
  const snap = await db.collection('groups').doc(code).collection('members').get();
  return snap.docs.map((doc) => ({ uid: doc.id, ...(doc.data() || {}) }));
}

/**
 * Best-effort FCM fan-out. Never throws: missing or invalid tokens are skipped
 * or cleared, and delivery failures are logged.
 */
async function sendToEntries(entries, notification, data) {
  const valid = (entries || []).filter(
    (entry) => entry && typeof entry.token === 'string' && entry.token.trim() !== '',
  );
  if (valid.length === 0) return;

  const messages = valid.map((entry) => ({
    token: entry.token.trim(),
    notification,
    data,
  }));

  try {
    const response = await messaging.sendEach(messages);
    functions.logger.info('FCM sendEach completed', {
      successCount: response.successCount,
      failureCount: response.failureCount,
    });

    const cleanups = [];
    response.responses.forEach((result, index) => {
      if (result.success) return;
      const entry = valid[index];
      if (isInvalidTokenError(result.error)) {
        cleanups.push(clearInvalidToken(entry.uid, entry.token));
      } else {
        functions.logger.warn('FCM delivery failed', {
          uid: entry.uid,
          code: result.error && result.error.code,
          error: result.error && result.error.message,
        });
      }
    });
    await Promise.allSettled(cleanups);
  } catch (error) {
    functions.logger.error('FCM sendEach failed', { error: error.message });
  }
}

async function collectRecipients(members, shouldNotify) {
  const entries = await Promise.all(
    members.map(async (member) => {
      if (!shouldNotify(member)) return null;
      const token = await getFcmToken(member.uid);
      return token ? { uid: member.uid, token } : null;
    }),
  );
  return entries.filter(Boolean);
}

function truncate(text, max) {
  return String(text || '').trim().slice(0, max);
}

exports.onMessageCreate = functions.firestore
  .document('groups/{code}/messages/{messageId}')
  .onCreate(async (snap, context) => {
    const message = snap.data();
    if (!message || !message.senderId) return;

    const { code, messageId } = context.params;
    const senderId = message.senderId;
    const isPing = message.type === 'PING';
    const senderName = truncate(message.senderName, 40) || 'A friend';
    const text = truncate(message.text, 140);
    const body = isPing
      ? `${senderName} wrote የት ነህ? ${text}`.trim()
      : `${senderName}: ${text || 'New message'}`.slice(0, 180);
    const notification = {
      title: isPing ? 'የት ነህ? · Ping' : 'YetNeh · ቻት',
      body,
    };
    const data = {
      type: isPing ? 'PING' : 'CHAT',
      code,
      messageId,
      senderId,
      link: `yetneh://join/${code}`,
    };

    try {
      const members = await getGroupMembers(code);
      const recipients = await collectRecipients(
        members,
        (member) =>
          member.uid !== senderId &&
          (isPing ? member.notifyPings !== false : member.notifyChat !== false),
      );
      await sendToEntries(recipients, notification, data);
    } catch (error) {
      functions.logger.error('onMessageCreate failed', {
        code,
        messageId,
        error: error.message,
      });
    }
  });

exports.onArrivalPinCreate = functions.firestore
  .document('groups/{code}/viewers/{viewerUid}/pins/{publisherUid}')
  .onCreate(async (snap, context) => {
    if (!snap.exists || !snap.data()) return;

    const { code, viewerUid, publisherUid } = context.params;
    try {
      const viewerSnap = await db
        .collection('groups')
        .doc(code)
        .collection('members')
        .doc(viewerUid)
        .get();
      if (!viewerSnap.exists) return;

      const viewer = viewerSnap.data() || {};
      if (viewer.notifyArrival === false) return;
      const alertIds = Array.isArray(viewer.arrivalAlertFriendIds)
        ? viewer.arrivalAlertFriendIds
        : [];
      if (!alertIds.includes(publisherUid)) return;

      const token = await getFcmToken(viewerUid);
      if (!token) return;

      const publisherSnap = await db
        .collection('groups')
        .doc(code)
        .collection('members')
        .doc(publisherUid)
        .get();
      const publisherName =
        (publisherSnap.exists && truncate(publisherSnap.data().name, 40)) || 'A friend';

      await sendToEntries(
        [{ uid: viewerUid, token }],
        {
          title: 'YetNeh · ደርሰዋል',
          body: `${publisherName} is nearby · ደርሰዋል`,
        },
        {
          type: 'ARRIVAL',
          code,
          viewerUid,
          publisherUid,
          link: `yetneh://join/${code}`,
        },
      );
    } catch (error) {
      functions.logger.error('onArrivalPinCreate failed', {
        code,
        viewerUid,
        publisherUid,
        error: error.message,
      });
    }
  });

exports.onMeetPinCreate = functions.firestore
  .document('groups/{code}/meetPin/current')
  .onCreate(async (snap, context) => {
    const meetPin = snap.data();
    if (!meetPin) return;

    const { code } = context.params;
    const creatorUid = meetPin.createdByUid || '';
    const creatorName = truncate(meetPin.createdBy, 40) || 'A friend';
    const title = truncate(meetPin.title, 60) || 'Meet Here';

    try {
      const members = await getGroupMembers(code);
      const recipients = await collectRecipients(
        members,
        (member) => member.uid !== creatorUid && member.notifyChat !== false,
      );
      await sendToEntries(
        recipients,
        {
          title: `YetNeh · ${title}`.slice(0, 100),
          body: `${creatorName} pinned ${title} · እዚህ እንገናኝ`.slice(0, 180),
        },
        {
          type: 'MEET_PIN',
          code,
          link: `yetneh://join/${code}`,
        },
      );
    } catch (error) {
      functions.logger.error('onMeetPinCreate failed', {
        code,
        error: error.message,
      });
    }
  });
