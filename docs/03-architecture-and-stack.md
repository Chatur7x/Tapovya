# Android and backend architecture

## Chosen stack

| Layer | Technology | Decision |
|---|---|---|
| Android | Kotlin, Jetpack Compose, Android Architecture Components | Native UI and direct camera/health access |
| Camera | Stable CameraX release | Capture photos and analyze workout frames |
| On-device vision | Evaluated pose model behind a small interface | Low-latency, private candidate rep counting |
| Local persistence | Room | Offline plans and logs |
| Sync | WorkManager | Retry confirmed changes and media uploads |
| Health data | Health Connect, optional | User-permitted activity import/export |
| API and agents | Python, FastAPI, typed schemas | AI integration and domain services |
| Database | PostgreSQL | Source-of-truth relational records |
| Files | Encrypted object storage | Private photos and optional short clips |
| Search | PostgreSQL full-text; pgvector only if justified | Product and knowledge retrieval |
| Operations | Managed containers, database, storage, telemetry | Reliable deployment with a small team |

Use current stable releases at implementation time. Pin and test versions in the build; do not start on alpha dependencies merely because they are newer. Android's CameraX release notes and Compose guidance are linked in [research](07-research-and-naming.md).

## System boundaries

```text
Android (Kotlin)
  Compose screens / ViewModels
  CameraX -> on-device pose/quality checks
  Room -> offline queue -> WorkManager sync
                  |
                  v
FastAPI (Python)
  Auth boundary / validation / rate limits
  Domain services: workout, food, care, products
  Agent coordinator and specialist tools
  Deterministic calculators and safety rules
                  |
                  +--> PostgreSQL
                  +--> private object storage
                  +--> approved model and catalogue providers
```

The mobile app owns live capture and local session state. The server owns cross-device confirmed history, product catalogue, plans, and agent decisions. Model providers never receive more user data than a task requires. API tokens remain on the server.

## Android structure

Suggested Gradle modules after the first working vertical slice: `app`, `core:data`, `core:network`, `feature:train`, `feature:eat`, `feature:care`, `feature:coach`. Keep a single app module initially if splitting would slow development. Use Compose, ViewModel, Kotlin coroutines/Flow, and repositories; avoid a custom framework.

## API contracts

Use versioned JSON schemas and generated clients if practical. Core endpoints: profile, plans, workout sessions, meal analyses and confirmation, care check-ins, products, weekly reviews, export/deletion. Photo upload uses short-lived signed URLs. All writes carry idempotency keys for offline retries. The server rejects calculations on unconfirmed AI proposals.

## Processing paths

**Workout:** CameraX frames -> local pose landmarks -> rep state machine -> user correction -> Room -> sync -> history. Raw video is not uploaded by default.

**Meal:** photo -> upload with consent -> image analysis -> candidate foods -> user correction -> food database match -> deterministic nutrient calculation -> saved record.

**Skin/hair:** guided capture -> image quality gate -> private storage -> comparison only with comparable images -> trend note -> routine review.

**Product:** barcode/OCR -> catalogue match -> source validation -> preference and allergen rules -> explained comparison.

## Operational targets

Set targets after a device pilot. Measure camera frame latency and battery drain on low/mid/high Android devices, API p95 latency, sync failure rate, model cost per completed analysis, and storage growth. Feature flags allow disabling a failing model without disabling logging.

