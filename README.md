# YetNeh · የት ነህ?

A clean, monochrome Android friend-locator and hangout app built with **Kotlin**, **Jetpack Compose**, **Google Maps**, and **Firebase** — with natural Amharic touches throughout and a **privacy-first location model**: your exact coordinates are published only to the specific friends you allow, never to a whole group.

## Features

- **Signature launch & monochrome UI** — Pure jet-black `YetNeh` splash screen, adaptive icon, hairline dividers, and automatic light/dark monochrome map styles.
- **4-tab layout**
  - **Map (`ካርታ`)** — Live Google Maps with landmarks, 3D buildings, pin clustering, approximate (~500m) fuzzy privacy circle, Meet-Here RSVP pins, reverse-geocoded place names, and one-tap **“የት ነህ?”** pings.
  - **Chat (`ቻት`)** — Group chat with *All / Plans* filter, Amharic quick-reply chips (`የት ነህ?`, `እመጣለሁ`, `5 ደቂቃ`, `ቡና?`, `አለሁ`), and shareable location/meetup cards.
  - **Crew (`ጓደኞች`)** — Circle switcher, shareable invite code card, member status, distance, and low-battery indicators.
  - **Settings (`ቅንብር`)** — Profile name, Ghost Mode & fuzzy-location defaults, Map theme (`Auto / Light / Dark`), Language (`EN + አማ / English / አማርኛ`), and notification preferences.
- **Front-and-center Ghost Mode (`ተደብቄያለሁ`)** — One-tap split pill at the top of the map for instant hiding, timed Ghost Mode, mutual Ghost rule, and per-friend visibility.
- **Real-time Firebase backend** — Google Sign-In, Email/Password auth, Guest mode, and live Cloud Firestore sync protected by [`firestore.rules`](firestore.rules), plus FCM notifications sent by [Cloud Functions](functions/index.js).
- **Resilient UX** — DataStore persistence, offline banner, haptic feedback, and a home-screen widget.

## Privacy & Sync Architecture

Location sharing is **per-viewer**, not shared with the entire group:

| Collection / doc | What it holds | Who can read / write |
| --- | --- | --- |
| `groups/{code}` | `inviteCode`, `name`, `createdByUid`, `createdAtMillis` | Signed-in users can read (so invite codes resolve); only the creator can update/delete |
| `groups/{code}/members/{uid}` | Profile, status, preferences, `locationPrecision` (`EXACT` / `APPROXIMATE` / `HIDDEN`), visibility lists | Group members can read; only `uid` can write, and only while a group member |
| `groups/{code}/viewers/{viewerUid}/pins/{publisherUid}` | Exact `latitude`, `longitude`, `updatedAtMillis` for one viewer | Only `viewerUid` can read; only `publisherUid` can write, and both must be group members |
| `groups/{code}/messages/{messageId}` | Append-only chat, pings, location/meetup cards | Group members can read; members can create their own messages; no edits or deletes |
| `groups/{code}/meetPin/current` | Meet-Here pin + `rsvps` map | Group members |
| `users/{uid}` | `fcmToken`, `displayName` | Only `request.auth.uid == uid` |

Key privacy guarantees enforced server-side by Firestore Security Rules:

- **Exact coordinates only to permitted friends.** Exact lat/long live exclusively in `viewers/{viewerUid}/pins/{publisherUid}` documents; a publisher writes their own pin into each allowed viewer's subcollection.
- **Fuzzy mode publishes only a coarse ~500m cell.** When `fuzzyLocationEnabled` is on, `locationPrecision` is `APPROXIMATE` and the client writes a grid-snapped cell centre (never exact GPS); exact coordinates are removed from every `viewers/.../pins` doc.
- **Ghost Mode publishes no coordinates.** `isGhosted == true` or `locationPrecision == 'HIDDEN'` requires `latitude`/`longitude` to be absent or `null` on `members/{uid}`; rules reject any write that leaves coordinates behind when hiding.
- **Strict field validation.** Allowed keys, string-length limits, `hiddenFromFriendIds`/`arrivalAlertFriendIds` list size (≤ 100 UIDs), numeric/int checks, valid invite codes (`^[A-Z0-9-]{3,24}$`), and message text ≤ 1000 characters.
- **Cloud Functions never write location data** — they only read notification preferences and FCM tokens to deliver chat/ping, arrival, and Meet-Here alerts. Invalid FCM tokens are pruned best-effort.

Deep links use the `yetneh` scheme, e.g. `yetneh://join/YET-429`, to open an invite code directly in the app.

## Tech Stack

- Kotlin + Jetpack Compose (Material 3)
- Google Maps SDK + Maps Compose
- Fused Location Provider (`play-services-location`) + Geocoder
- Firebase Auth + Cloud Firestore + Cloud Messaging + Cloud Functions (Node 20)
- Jetpack DataStore Preferences

## Setup (to build from source)

1. **Google Maps API Key**
   - Copy `local.properties.example` to `local.properties`.
   - Set `MAPS_API_KEY` to your **Maps SDK for Android** key from Google Cloud Console.
2. **Firebase**
   - Follow [FIREBASE_SETUP.md](FIREBASE_SETUP.md) to link the Firebase project, enable Auth/Firestore/FCM, install `firestore.rules`, and deploy functions.
   - Place your `google-services.json` inside `app/`.
   - **Never use Firestore test mode with real location data** — deploy `firestore.rules` before inviting friends.
3. **Run**
   - Open the project in Android Studio, click **Sync Project with Gradle Files**, and hit **Run**.

> **Note:** Both `local.properties` and `app/google-services.json` are excluded in `.gitignore` so API keys and Firebase configs stay private.

## Sharing with Friends

- **Debug APK:** `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk` (or **Build → Build Bundle(s) / APK(s) → Build APK(s)**). Upload it to a **GitHub Release** so friends can install it without building the project.
- **Release APK:** `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`; a signed copy is also kept at `app/release/app-release.apk`. See [DEPLOYMENT.md](DEPLOYMENT.md) for the full release checklist.

## Testing

1. Install the APK on **two phones** and sign in with two different accounts (Google, Email/Password, or Guest).
2. On phone A, create a group and share the invite code (or the `yetneh://join/YET-429` deep link); join with phone B.
3. Verify live member status, chat/ping notifications, Meet-Here RSVPs, and arrival alerts.
4. Verify privacy rules:
   - Toggle **Ghost Mode** on phone A → phone B must stop seeing A's exact pin, and Firestore must contain no `latitude`/`longitude` on A's member doc.
   - Enable **fuzzy location** → phone B sees the approximate circle, A's member doc has `locationPrecision: APPROXIMATE` with only a snapped ~500m cell centre, and no exact pins exist under `viewers/.../pins`.
   - Use **per-friend visibility** → only the allowed viewer gets a doc under `viewers/{viewerUid}/pins/{publisherUid}`.
5. Check Cloud Functions logs with `firebase functions:log` in `functions/`.
