const { onRequest, onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentUpdated, onDocumentCreated } = require("firebase-functions/v2/firestore");
const admin = require("firebase-admin");

admin.initializeApp();
const db = admin.firestore();

async function assertUniversityAdmin(uid) {
  if (!uid) throw new HttpsError("unauthenticated", "Authentication required.");
  const snap = await db.collection("users").doc(uid).get();
  if (!snap.exists || snap.data().accountType !== "university_admin") {
    throw new HttpsError("permission-denied", "University Admin privileges required.");
  }
}

/**
 * Trusted server-side Gemini AI proxy (no API key shipped in Android APK).
 * Configure secret: firebase functions:secrets:set GEMINI_API_KEY
 */
exports.analyzeEvent = onRequest({ secrets: ["GEMINI_API_KEY"] }, async (req, res) => {
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });
  const { title = "", description = "" } = req.body || {};
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    return res.status(503).json({ error: "GEMINI_API_KEY not configured." });
  }

  try {
    const prompt = `Analyze this campus event and return ONLY valid JSON with fields: primaryCategory (string), secondaryCategories (string[]), skills (string[]), eventType (Workshop|Hackathon|Seminar|Competition|Talk|Cultural|Sports|Club Meetup), summary (1 concise sentence). Title: ${title}. Description: ${description}`;
    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${apiKey}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
          generationConfig: { responseMimeType: "application/json" },
        }),
      }
    );
    const data = await response.json();
    const text = data?.candidates?.[0]?.content?.parts?.[0]?.text || "{}";
    const parsed = JSON.parse(text);
    return res.json(parsed);
  } catch (err) {
    return res.status(500).json({ error: "AI analysis failed", details: String(err) });
  }
});

exports.assessModeration = onRequest({ secrets: ["GEMINI_API_KEY"] }, async (req, res) => {
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });
  const { title = "", description = "", venue = "" } = req.body || {};
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) return res.status(503).json({ error: "GEMINI_API_KEY not configured." });

  try {
    const prompt = `Assistive campus event moderation check. Return ONLY JSON with fields: flaggedReasons (string[]), spamRiskScore (0..100 int), summaryNote (string). Never approve or reject automatically. Event: title=${title}, venue=${venue}, description=${description}`;
    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${apiKey}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
          generationConfig: { responseMimeType: "application/json" },
        }),
      }
    );
    const data = await response.json();
    const text = data?.candidates?.[0]?.content?.parts?.[0]?.text || "{}";
    return res.json(JSON.parse(text));
  } catch (err) {
    return res.status(500).json({ error: "AI moderation check failed", details: String(err) });
  }
});

/**
 * Trusted server-side organiser verification action.
 */
exports.reviewOrganiserVerification = onCall(async (request) => {
  await assertUniversityAdmin(request.auth?.uid);
  const { organiserUid, status, notes = "" } = request.data || {};
  if (!organiserUid || !["VERIFIED", "REJECTED", "SUSPENDED"].includes(status)) {
    throw new HttpsError("invalid-argument", "Invalid verification decision.");
  }

  const now = admin.firestore.Timestamp.now();
  const batch = db.batch();
  batch.update(db.collection("organiser_verifications").doc(organiserUid), {
    status,
    adminNotes: notes,
    reviewedBy: request.auth.uid,
    reviewedAt: now,
  });
  batch.update(db.collection("users").doc(organiserUid), {
    verificationStatus: status.toLowerCase(),
    updatedAt: now,
  });
  batch.update(db.collection("communities").doc(organiserUid), {
    isVerified: status === "VERIFIED",
    verificationStatus: status.toLowerCase(),
    updatedAt: now,
  });
  await batch.commit();
  return { ok: true };
});

/**
 * Sends FCM push notification whenever a new campus announcement is published.
 */
exports.onAnnouncementCreated = onDocumentCreated("announcements/{id}", async (event) => {
  const data = event.data?.data();
  if (!data) return;
  await admin.messaging().send({
    topic: "campus_announcements",
    notification: {
      title: data.title,
      body: data.description?.slice(0, 140) || "New campus announcement",
    },
    data: {
      type: "ANNOUNCEMENT",
      announcementId: event.params.id,
    },
  });
});

/**
 * Sends FCM push notifications when an event's venue, schedule, or cancellation changes.
 */
exports.onEventUpdated = onDocumentUpdated("events/{eventId}", async (event) => {
  const before = event.data?.before.data();
  const after = event.data?.after.data();
  if (!before || !after) return;

  let title = null;
  let body = null;
  if (!before.isCancelled && after.isCancelled) {
    title = `Event Cancelled: ${after.title}`;
    body = after.moderationNotes || "This event has been cancelled.";
  } else if (before.venue !== after.venue) {
    title = `Venue Updated: ${after.title}`;
    body = `New venue: ${after.venue}`;
  } else if (before.startAt?.toMillis?.() !== after.startAt?.toMillis?.()) {
    title = `Schedule Updated: ${after.title}`;
    body = "The event schedule has been updated. Check Event Details.";
  }
  if (!title) return;

  const regsSnap = await db.collectionGroup("registrations")
    .where("eventId", "==", event.params.eventId)
    .get();

  for (const reg of regsSnap.docs) {
    const studentUid = reg.ref.parent.parent?.id;
    if (!studentUid) continue;
    const userDoc = await db.collection("users").doc(studentUid).get();
    const fcmToken = userDoc.data()?.fcmToken;
    const remindersEnabled = userDoc.data()?.eventRemindersEnabled !== false;
    if (fcmToken && remindersEnabled) {
      await admin.messaging().send({
        token: fcmToken,
        notification: { title, body },
        data: { eventId: event.params.eventId },
      }).catch(() => null);
    }
  }
});
