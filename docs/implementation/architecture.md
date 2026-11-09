# Tapovya — Architecture

## System overview

```mermaid
flowchart LR
    subgraph Android["Android app (Kotlin + Compose)"]
        UI["Compose UI\n(feature screens)"]
        VM["ViewModels\n(unidirectional state)"]
        Repo["AppRepository\n(local-first)"]
        Room[("Room DB\n(tapovya.db)"]
        Files[("App-private photos/\nexports/")]
        Logic["Deterministic logic\n(energy, nutrition,\nrep counter, ingredients,\ncoach rules)"]
        Sync["SyncEngine + SyncWorker\n(WorkManager, 6h)"]
        UI --> VM --> Repo
        Repo --> Room
        Repo --> Files
        VM --> Logic
        Repo --> Sync
    end

    subgraph Backend["FastAPI backend (optional)"]
        API["REST API\n(37 routes, OpenAPI)"]
        Agents["Agents\n(planner, training, meal vision,\nproduct, skin/hair, safety)"]
        LLM["LLM provider\n(mock default | OpenAI-compatible)"]
        PG[("PostgreSQL / SQLite\n(Alembic migrations)")]
        Media[("Local file storage\n(object-storage adapter)")]
        API --> Agents --> LLM
        API --> PG
        API --> Media
    end

    Sync --"HTTPS (Retrofit, idempotent upserts)"--> API
```

## Key decisions

| Decision | Choice | Why |
|---|---|---|
| App structure | Single `:app` module, feature packages | The recommended multi-module split adds Gradle overhead without benefit at this size; packages give the same boundaries. Moving to `android/core` + feature modules is mechanical later. |
| DI | Koin (no codegen) | Zero annotation-processing coupling; one less KSP participant; trivially debuggable. Hilt is a fine future swap. |
| Local-first | Room is the single source of truth for UI; server is a mirror | Offline logging works by default; sync becomes an optimization, not a requirement. |
| IDs | Client-generated UUID strings everywhere | Natural idempotency: replayed pushes upsert instead of duplicating. |
| AI | Deterministic rules by default; LLM only rewrites text | Numbers never come from a model. Model failure degrades to rules (tested). |
| Auth | Opaque token, PBKDF2 passwords | Prototype-grade with a documented upgrade path (JWT/OIDC); no secrets in APK. |
| Fonts | Bundled Chakra Petch + Geist + Geist Mono (all SIL OFL 1.1) | Design spec compliance with license notices in `android/licenses/`. |

## Data flow example — logging a meal from a photo

1. `MealCaptureScreen` (CameraX) writes a JPEG to app-private `photos/meals/`.
2. `MealReviewScreen` → `CoachService.analyzeMealPhoto` → `DemoFoodVision` (on-device, deterministic, **labeled "demo analysis • simulated"**) or a configured cloud provider.
3. Candidates render with editable portions and confidence; totals update live.
4. On **Confirm & save**: meal + items are written to Room with `status=confirmed` and per-item provenance (`user_confirmed`, `confidence`). Nothing is stored as fact before confirmation.
5. If a server is configured, `SyncWorker` pushes the meal via idempotent upserts.

## Sync model

- Push: rows with `syncedAt = 0` are upserted by client UUID (safe retries).
- Pull: the app fetches all server rows and imports only records whose IDs are absent locally. A local QA check restored a remote workout into Train history.
- Account binding: the local database is tied to the first connected user ID; changing accounts requires export and local erase. Existing installs also retain the original account email during token migration.
- Existing-record updates, session deletion, photo transfer, and cursor-based incremental pulls are pending. Meal, product, and skin/hair deletion markers now travel in both directions.
