# Connecting YetNeh to Firebase

YetNeh uses **Firebase Auth**, **Cloud Firestore**, **Cloud Messaging (FCM)**, and **Cloud Functions** for real multi-phone sync. Security is enforced server-side by [`firestore.rules`](firestore.rules) — **do not use Firestore test mode with real location data**, because test mode exposes everyone's coordinates to anyone with the database URL.

## 1. Link the Firebase project

1. Go to the [Firebase Console](https://console.firebase.google.com/) and link it to your existing **`yetneh`** Google Cloud project (or create a new Firebase project).
2. Add an **Android app** with package name:
   ```
   com.yetneh.app
   ```
3. Register the **SHA-1 certificate fingerprint** for Google Sign-In:
   - Debug: `keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android`
   - Release: use your release keystore kept **outside the repo** (see [DEPLOYMENT.md](DEPLOYMENT.md)).
   - Paste the SHA-1 into **Project settings → Your apps → SHA certificate fingerprints**, then download the updated `google-services.json`.
4. Download **`google-services.json`** and drop it into `app/google-services.json` in your project folder.
   (It is gitignored and must never be committed.)

## 2. Enable Authentication

In **Build → Authentication → Sign-in method**, enable:

- **Google** (requires the SHA-1 above)
- **Email/Password**
- **Anonymous** (for Guest mode)

Add your own account under **Authentication → Users** while testing.

## 3. Create Firestore & install security rules

1. In **Build → Firestore Database**, click **Create database** and choose a production location near your friends (e.g. `us-central1` or `europe-west1`).
2. **Do NOT start in test mode.** Pick **Production mode**, then deploy the included ruleset:
   ```bash
   # from your project root
   firebase deploy --only firestore:rules
   ```
   Or paste the full contents of `firestore.rules` into **Firestore Database → Rules** and click **Publish**.
3. Confirm the rules are live: signed-in users can read `groups/{code}`, only group members can read `members` and `messages`, and `viewers/{viewerUid}/pins/{publisherUid}` is readable only by `viewerUid`.

> If you ever created the database in test mode, deploy `firestore.rules` immediately and remove any test data containing real locations.

## 4. Enable Cloud Messaging & deploy Cloud Functions

1. **Cloud Messaging (FCM)** is enabled automatically for the Firebase project; no extra console step is required.
2. Install the Firebase CLI (Node 20 recommended) if you don't have it:
   ```bash
   npm install -g firebase-tools
   firebase login
   firebase use <your-firebase-project-id>
   ```
   Add a `firebase.json` at the project root (or use Firebase Console / `firebase init`) pointing `firestore.rules` to `firestore.rules` and `functions.source` to `functions`, with `functions.runtime: "nodejs20"`.
3. Install function dependencies and deploy:
   ```bash
   cd functions
   npm install
   npm run deploy      # firebase deploy --only functions
   ```
   This deploys three triggers:
   - `onMessageCreate` — chat/ping notifications respecting `notifyChat` / `notifyPings`
   - `onArrivalPinCreate` — "X is nearby · ደርሰዋል" alerts for `arrivalAlertFriendIds` when `notifyArrival` is on
   - `onMeetPinCreate` — Meet-Here pin alerts respecting `notifyChat`
4. Tail logs with `npm run logs` (`firebase functions:log`) in `functions/`.

## 5. Build & test with two phones

1. Open the project folder in Android Studio, sync Gradle, then build a debug APK:
   ```
   ./gradlew assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`.
2. Install the APK on **two phones** and sign in with two different accounts.
3. Phone A: create a group and share the invite code (or `yetneh://join/YET-429` deep link). Phone B: join with that code.
4. Test live pins, chat, `የት ነህ?` pings, Meet-Here RSVPs, and arrival alerts.
5. Test privacy: turn on **Ghost Mode** on phone A and confirm phone B stops seeing A's pin immediately, A's exact pin under `viewers/{B}/pins/{A}` is deleted, and A's `groups/{code}/members/{uid}` document carries no `latitude`/`longitude`. Then turn off Ghost Mode, enable **fuzzy location**, and confirm B only sees a ~500m approximate circle while A's exact pin stays deleted.

The FCM token is saved only in `users/{uid}` (readable/writable by that UID alone); Cloud Functions read it server-side and delete expired tokens automatically.
