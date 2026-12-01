# Green Stage Enhancements — Configuration & Deployment Guide

## 1. Preserved Architecture
Green Stage keeps its existing Kotlin + Jetpack Compose + Material 3 + MVVM + Repository architecture, typography (`RobotoMono` and `Manrope`), color palette, and manual dependency wiring in `GreenStageApplication.kt`.

## 2. University Admin Provisioning (Trusted Process)
Self-registration only creates `student` or `admin` (organiser, starting with `verificationStatus = "pending"`) accounts. `firestore.rules` blocks any client from setting `accountType: "university_admin"` or `verificationStatus: "verified"`.

To provision a University Admin in Firebase:
1. Create the user in Firebase Authentication (or sign up a dedicated account).
2. In the Firebase Console (Firestore) or using Firebase Admin SDK, set `users/{uid}.accountType = "university_admin"`.
3. In local Mock Demo Mode (`GreenStageApplication.USE_MOCK_REPOSITORIES = true`), use **"Continue as University Admin"** on the Login screen (`uadmin@greenstage.demo`).

## 3. Firestore Rules, Indexes & Storage
Deploy the updated rules and indexes:
```bash
firebase deploy --only firestore:rules,firestore:indexes
```
Ensure **Firebase Storage** is enabled in the Firebase Console so organiser supporting verification documents upload to `verification_docs/{uid}/...` (if Storage is not yet enabled, the app safely falls back to storing the selected document reference name).

## 4. Firebase Cloud Functions & AI Backend (Optional)
Ready-to-deploy Cloud Functions live in `functions/index.js` and `functions/package.json`:
- `analyzeEvent` & `assessModeration`: server-side Gemini AI proxy using the `GEMINI_API_KEY` secret (zero API keys are stored in the Android APK).
- `reviewOrganiserVerification`: trusted server-side verification status update.
- `onAnnouncementCreated` & `onEventUpdated`: FCM push triggers for campus announcements, cancellations, venue changes, and schedule updates.

To deploy Cloud Functions:
```bash
cd functions && npm install
firebase functions:secrets:set GEMINI_API_KEY
firebase deploy --only functions
```
Then optionally configure the deployed base URL in `local.properties` or `gradle.properties`:
```properties
AI_BACKEND_URL=https://<region>-<project-id>.cloudfunctions.net
```
When `AI_BACKEND_URL` is empty or unreachable, `HybridEventAiService` automatically falls back to `LocalSemanticAiService` (on-device concept ontology + TF-IDF cosine similarity + extractive summarization + deterministic moderation assistance).
