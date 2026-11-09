# Tapovya — Privacy map

What data exists, where it lives, when it leaves the device. This is the technical
companion to the in-app consent screens.

| Data | Stored | Default location | Leaves device? | When |
|---|---|---|---|---|
| Profile (name, height, weight, experience) | DataStore (Android) / `profiles` (server) | Device only | Not currently synced from Android | — |
| Preferences, goals, allergies | DataStore / `preferences` | Device only | Cloud consent, dietary preferences, allergies, and region are sent to a connected server when cloud consent changes | Preference update |
| Consent states | DataStore / `consents` | Device only | Only cloud image consent is sent to a connected server | When changed in Settings |
| Training sessions, sets | Room `sessions`, `set_logs` / server tables | Device only | Only if connected | Sync push (idempotent) |
| Movement observations (camera rep counts) | Room `movement_observations` / server | Device only | Only if connected | Sync push (metadata: count, confidence, method — **no video, no frames**) |
| Meals + items (with estimate provenance) | Room `meals`, `meal_items` / server | Device only | Only if connected | Sync push (nutrition numbers only) |
| Meal photos | App-private `photos/meals/` | Device by default | Only when a server is connected and cloud-image consent is enabled; then sent to the server and configured vision model | User starts photo analysis |
| Product scans + analysis | Room `product_scans` / server | Device only | Only if connected | Sync push (scan text and a provenance summary; full local analysis is not uploaded) |
| Product label photos | Captured for OCR only | Never stored by the OCR flow | No | OCR runs on-device (ML Kit) |
| Skin & hair photos | App-private `photos/skinhair/` | Device only | **Never in v1** | — |
| Skin & hair journal entries | Room `skinhair_entries` / server | Device only | Only if connected (text metadata only) | Sync push |
| Coach messages | Room `coach_messages` / server | Device only | Not currently synced from Android | — |
| Auth token (server mode) | Keystore-encrypted value in DataStore | Device | Sent as `Authorization: Bearer` to the connected server | Server calls |
| Crash/usage analytics | **None** | — | — | — |

## Consent gates (Android)

| Consent | Controls | Default |
|---|---|---|
| Camera use | Capture screens (meal, label, skin/hair, rep counting) | Off until user allows |
| Store photos on device | Writing to `photos/` | Off |
| Cloud image analysis | Gates meal-photo transfer to the connected server and configured vision model | **Off** |
| Health Connect | Not yet implemented (planned) | Off, marked "soon" |
| Reminders | Local notifications only | Off |

Each gate is separately revocable in Settings and stored with a text version (`2026-11-v1`).

## Backend-side protections

- Per-user ownership enforced on every route (tested: cross-user access returns 404).
- Passwords: PBKDF2-HMAC-SHA256, 240k iterations, per-user salt. Tokens stored as SHA-256 hashes only. Each login has an independent revocable session; repeated failed logins are limited per account and peer IP.
- Upload endpoint: size (≤10 MB) and type (JPEG/PNG/WebP) limits; consent-gated (403 otherwise).
- Meal analysis transfers the photo to the configured vision provider only when cloud consent is enabled on Android and the backend. The model provider's own retention policy must be reviewed before production deployment.
- Audit events store kinds and counts only — never photos, credentials, or raw prompts.
- Account deletion hard-deletes rows (FK cascade) and stored files (tested).
- Exports include metadata rows, not photo binaries.

## What we deliberately do not do

- No third-party analytics, ads SDKs, or tracking.
- No shaming loops (missed workouts produce a "fresh week starts now" message, not guilt copy).
- No diagnosis, medication language, or calorie-restriction encouragement (safety gate + copy review).
- No "clean"/"chemical-free"/"toxin-free" product language — measurable attributes only.
