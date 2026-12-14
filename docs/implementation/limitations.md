# Tapovya — verified scope and limits (2026-12-14)

## Verified locally

- FastAPI: 56 tests pass; Alembic upgrades the existing SQLite database through `0003_auth_attempts`.
- Auth: live API check confirmed two simultaneous logins and independent logout.
- Android: debug APK builds; 46 unit tests pass. Novaro_QA emulator reached fresh and demo onboarding, Today, Train, Food, Progress, Coach, account connection, and sync. A workout uploaded to the backend. The updated debug APK installed and opened on a Pixel 8a running Android 17. All six packaged ARM64 libraries have 16 KB LOAD alignment and APK zip alignment passes.
- On Pixel 8a running Android 17, the December debug build installed in place. Offline demo onboarding, a meal correction with immediate daily-total refresh, product ingredient notes and history, workout set history, and skin-journal add/delete and comparison were exercised. The local app now includes meal, workout, and product detail/history screens, all-record lists, and user-supplied unlisted-food entry. Android unit tests, debug build, and lint passed. The unlisted-food form compiled and installed but has not yet been manually exercised on-device.

## Capabilities with limits

| Area | Current behavior |
|---|---|
| Meal photo | Offline mode uses a clearly labeled simulation. With cloud consent, a connected backend, and a configured image-capable OpenAI-compatible model, actual image bytes go to the provider and suggestions require user confirmation. Provider request is covered by a mocked test; no real model key was available for live verification. |
| Products | On-device OCR/barcode capture and manual ingredients; connected analysis calls the backend. Open Food Facts lookup is optional and disabled by default. Shopping inventory, price comparison, and ranked retailer recommendations are not implemented. |
| Workout camera | CameraX/ML Kit pose counting exists with manual correction. Physical-device accuracy has not been validated. |
| Skin/hair | Local photo journal, compare, and conservative guidance exist. Clinical diagnosis and proven day-to-day change measurement are not offered. |
| Sync | Authenticated upload works. New server records are imported into Room. An emulator check restored a backend-created workout and displayed it in Train history. Existing record updates, session deletion, and photo recovery remain incomplete; meal/product/journal tombstones now propagate. |
| Health Connect | Consent placeholder only; integration is pending. |
| SaaS | Backend accounts, per-device token sessions, export/delete, and cloud endpoints exist. Hosting, billing, email verification, password reset, production edge controls, and operations are pending. A Compose deployment handoff exists, but no server is ready. |
| Release | A signed GitHub preview.1 APK exists. The newer December changes are currently installed only as a debug build on the Pixel and are not yet in a release. Production deployment is unconfigured. |

## Next engineering steps

1. Implement conflict-aware updates, session deletion, and paginated pulls, then verify full cross-device round trips.
2. Run camera, OCR, barcode, and pose flows on physical Android devices; improve accessibility and performance from measurements.
3. Configure and evaluate a real vision provider, finish production auth protections and account recovery, then prepare signed builds and hosted services.
