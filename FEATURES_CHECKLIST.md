# YetNeh — Do / Don't Checklist

Use this when planning the next sprint. Keep every change consistent with the privacy-first model (ghost mode, fuzzy zones, viewer-only exact pins).

## ✅ DO — Privacy & Trust

- [ ] Make **Ghost Mode** a prominent toggle on the home screen, not buried in Settings
- [ ] Show a **Privacy Dashboard**: who sees exact location, who sees fuzzy, who’s blocked, last share time
- [ ] Use **just-in-time permissions** — ask for location only when the user tries to share, explain why (Amharic + English)
- [ ] Keep **per-friend visibility**: hide from specific people without leaving the crew
- [ ] Log audit events: “X saw your exact location at 2:14 PM” — visible to the owner only
- [ ] Auto-expire **temporary location shares** (15 / 30 / 60 min) — never share forever by default
- [ ] Respect battery: slow polling < 20%, speed up when charging
- [ ] Keep exact pins under `viewers/{viewerUid}/pins/{publisherUid}` only — never broadcast exact coords publicly

## ❌ DON'T — Privacy & Trust

- [ ] Don’t request location at install time if the user hasn’t tapped “share”
- [ ] Don’t show exact friend locations to anyone who hasn’t been granted viewer access
- [ ] Don’t store location history server-side unless both parties opt in
- [ ] Don’t make Ghost Mode hard to find or slow to toggle
- [ ] Don’t register a CI throwaway signing key in Firebase and expect it to work across releases

---

## ✅ DO — UI/UX

- [ ] Map-first home screen: friends as live pins with initials/avatars
- [ ] “Crew” pill at bottom showing who’s visible to you, with online/away dots
- [ ] Keep **የት ነህ?** (“Where are you?”) branding visible — app icon, splash, headline
- [ ] Dark mode support (map reads well at night)
- [ ] Floating chat heads for active conversations while map stays open
- [ ] Message status: Sending → Sent → Delivered → Read
- [ ] Haptic feedback when a friend arrives nearby or a pin is dropped
- [ ] Home-screen widget showing crew status at a glance

## ❌ DON'T — UI/UX

- [ ] Don’t make the map a secondary tab — it’s the main view
- [ ] Don’t hide the Ghost toggle behind 3+ taps
- [ ] Don’t clutter the home screen with ads or non-core features
- [ ] Don’t use tiny touch targets for map pins or RSVP buttons

---

## ✅ DO — Features

- [ ] **Meet-Here pin**: long-press map → set expiry (30 min / 1 hr / until I leave) → share with crew
- [ ] RSVP buttons (Going / Maybe / Can’t) with countdown timer on pins
- [ ] **Temporary sharing** for exact location (time-boxed consent)
- [ ] **Crew codes** + QR invite (scan to join, no typing)
- [ ] Multiple crews (family, close friends, coworkers) with separate visibility per crew
- [ ] Status messages (“At coffee”, “Gym”, “Driving”) under your pin
- [ ] Quick emoji reactions on pins/chat (👋 🔥 😴)
- [ ] Location history trail (last 24h, opt-in per friend, mutual visibility)

## ❌ DON'T — Features

- [ ] Don’t build real-time voice/video — chat is enough for v1
- [ ] Don’t add social discovery (finding strangers nearby) — violates privacy model
- [ ] Don’t require phone number — email/Google/guest sign-in only
- [ ] Don’t make crew codes guessable/sequential

---

## ✅ DO — Technical

- [ ] Offline queue: chat + location updates sync when reconnected
- [ ] Battery-aware polling intervals
- [ ] Keep APK under ~25 MB
- [ ] CI builds with your `DEBUG_KEYSTORE_BASE64` so Google Sign-In works on release APKs
- [ ] Unit tests pass before every merge (target 7/7 green)

## ❌ DON'T — Technical

- [ ] Don’t commit `local.properties`, `google-services.json`, keystores, APKs, or `.idea/`
- [ ] Don’t use `setup-android@v3` — it’s deprecated and breaks on GitHub runners
- [ ] Don’t skip license acceptance for `platforms;android-37`
- [ ] Don’t hardcode API keys or map tokens in source

---

## Suggested build order

1. **UI/UX pass** — map-first home, Ghost toggle, Amharic branding, dark mode
2. **Temporary sharing** — high value, low risk
3. **Privacy Dashboard** — reinforces your core promise
4. **Chat bubbles + reactions** — engagement layer
