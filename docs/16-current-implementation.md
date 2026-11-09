# Current implementation (2026-11-08)

The active Android and backend source is in this project. The earlier scaffold is archived in `archive/milestone1/`. `docs/01-*` through `docs/15-*` and `design/prototype.html` hold the product and design plan; `docs/implementation/` documents the imported code.

## Working locally

- Native Android app in Kotlin/Compose with Room, CameraX, ML Kit, Koin, onboarding, workout logging, food, product, skin/hair journals, progress, coach, and settings. Today, Train, and Food were redesigned with clearer hierarchy and quick actions.
- FastAPI backend with Alembic, account ownership, independent revocable login sessions, workout and meal APIs, agent endpoints, consent controls, export/delete, and optional Open Food Facts lookup.
- Android registration and authenticated upload have been exercised against the local backend. Debug APK builds, 46 Android unit tests and Android lint pass; 56 backend tests and Ruff pass. Pixel 8a physical-device launch reached the welcome screen.
- Optional connected meal photo analysis now sends image bytes through the backend provider adapter only with cloud consent. Offline demo analysis remains clearly labeled as simulated. A real hosted vision model has not been configured or live tested.

## Release blockers and next work

- Sync restores new server records into Room; a backend-created workout appeared in emulator Train history. Meal, product, and skin/hair deletion markers now propagate; existing-record conflicts, session deletion, and photos remain incomplete.
- Health Connect is a placeholder. Camera inference and pose quality still need physical-device verification beyond app launch.
- The Android token is encrypted with Android Keystore before storage in DataStore; legacy tokens migrate on app launch. Server login attempt limiting and per-device logout exist. Password reset, email verification, and broader production auth controls are pending.
- Product shopping recommendations and retailer inventory are not implemented. Online ingredient lookup is opt-in via backend configuration.
- SaaS hosting, billing, email flows, production monitoring, and signed release builds are pending. The server is not ready; see `deploy/README.md` for the deployment handoff and `docs/17-deep-audit-2026-11-08.md` for the audit.

See `docs/implementation/limitations.md` for the capability matrix. The source and tests are authoritative when older planning text differs.
