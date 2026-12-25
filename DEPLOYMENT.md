# YetNeh Release Checklist

Run through this list before sharing a release APK or Play build with friends. Never ship with Firestore test mode or an unrestricted Maps API key.

## 1. Backend: Firestore security rules

```bash
cd <your-project-folder>
firebase deploy --only firestore:rules
```

Verify in Firebase Console → **Firestore Database → Rules** that the deployed ruleset contains `rules_version = '2';` and the privacy invariant in `privateCoordinatesOk()` (no `latitude`/`longitude` when `locationPrecision` is `HIDDEN`/missing or `isGhosted == true`; `APPROXIMATE` carries only a snapped ~500m cell; exact coordinates live only in `viewers/{viewerUid}/pins/{publisherUid}`).

## 2. Backend: Cloud Functions (Node 20)

```bash
cd functions
npm install
npm run deploy      # firebase deploy --only functions
npm run logs        # confirm onMessageCreate, onArrivalPinCreate, onMeetPinCreate are deployed
```

Make sure `functions` uses the **same Firebase project** as `app/google-services.json` and that Cloud Messaging is enabled.

## 3. Google Maps API key restrictions

In Google Cloud Console → **APIs & Services → Credentials**, restrict the key stored in `local.properties` (`MAPS_API_KEY`):

- **Application restriction:** Android app, package `com.yetneh.app`, with the **SHA-1** of your release keystore (kept outside the repo).
- **API restriction:** *Maps SDK for Android* only (and *Geocoding API* only if used by reverse geocoding).
- Remove any debug-only or unrestricted keys from production configs.

Also confirm **Authentication → Settings → Authorized domains** and the Google Sign-In OAuth client use the release SHA-1 from that keystore.

## 4. Signing keystore & release build

- Keep the release `.jks` / `.keystore` in a folder **outside the repo** (e.g. `%USERPROFILE%\Documents\Keystores`; `*.jks`/`*.keystore` are gitignored). Never commit passwords or keystores.
- Confirm Gradle signing config points at that keystore.
- **Test ProGuard / R8 first** so Firebase, Maps, Compose, and widget classes survive obfuscation:
  ```bash
  ./gradlew assembleRelease
  ```
  Review `app/build/outputs/mapping/release/mapping.txt` (a copy is also in `app/release/mapping.txt`).
- Smoke-test the R8 build on a device before distributing; fix any missing `@Keep` / consumer rules if a class is stripped.
- Distribute `app/build/outputs/apk/release/app-release.apk` (or the signed APK at `app/release/app-release.apk`).

## 5. Privacy verification with two accounts

Install the release APK on **two phones** with two different Firebase accounts, join the same invite code (e.g. `yetneh://join/YET-429`), and check:

1. **Exact sharing:** with `locationPrecision = EXACT` and sharing on, phone B sees phone A's pin written only to `groups/{code}/viewers/{B}/pins/{A}`.
2. **Fuzzy location:** enable fuzzy (~500m) mode on A → B sees the approximate circle; A's `members/{A}` doc has `locationPrecision = APPROXIMATE` with only a snapped ~500m cell centre, and A's exact pin under `viewers/{B}/pins/{A}` is deleted.
3. **Ghost Mode:** toggle `ተደብቄያለሁ` on A → B immediately loses A's exact pin; A's `members/{A}` doc has no `latitude`/`longitude` and `isGhosted = true`.
4. **Per-friend hiding / mutual Ghost:** add B to `hiddenFromFriendIds` and confirm B can no longer read A's pin under `viewers/{B}/pins/{A}`.
5. **Rules denial:** confirm a signed-in non-member cannot read `groups/{code}/members` or `messages`, cannot write `viewers/{viewerUid}/pins/{publisherUid}`, and cannot read another user's `users/{uid}`.
6. **Notifications:** verify a `የት ነህ?` ping, an arrival alert, and a Meet-Here pin each deliver to the intended device and respect `notifyPings` / `notifyChat` / `notifyArrival`.

## 6. Optional: Crashlytics

Crashlytics is **optional**. If enabled, add `firebase-crashlytics-ktx` and the Crashlytics Gradle plugin, then upload the release deobfuscation mapping (`./gradlew crashlyticsUploadDeobsRelease` or `firebase crashlytics:mapping-file:upload`) so R8 stack traces are symbolicated. Never log raw coordinates or FCM tokens to Crashlytics.
