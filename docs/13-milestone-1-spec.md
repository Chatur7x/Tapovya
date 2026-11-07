# Milestone 1 implementation specification — vertical slice

**Status:** Build-ready spec for `developer`
**Scope:** One end-to-end path (goal → workout → log → meal photo + confirm → one care photo → weekly summary)
**Sources:** `docs/01`–`06`, `09`–`12`, `README.md`, `design/prototype.html`
**Repo state at writing:** documentation only; no `android/` or `backend/` code.

---

## 1. Problem statement

Tapovya's plan requires an offline-first Android client and a typed backend that separates AI proposals from user-confirmed records. Nothing exists yet, so the riskiest assumptions are architectural: can a single vertical slice keep every number provenance-tagged, survive offline, dedupe retries, and run end-to-end with no AI provider or API keys? Milestone 1 exists to prove that path before module breadth.

## 2. Context

- Product principle (README, `docs/04`): **capture → confirm → calculate → suggest → review**. AI may propose; trusted code calculates totals and enforces hard constraints.
- Milestone 1 (`docs/06` line 15–17): set a goal → receive a workout → record it → photograph and confirm a meal → take one guided care photo → receive a weekly summary.
- `docs/09` already fixes: repository shape, `/v1` resource names, idempotency keys on writes, proposal vs confirmed separation, provenance fields, forward-only migrations.
- Meal image analysis cannot establish portions; therefore analysis returns candidates + questions and confirmation is a separate resource (`docs/02`, `docs/09`).
- Allergies are hard filters that fail closed (`docs/05`).
- No AI provider, keys, or licensed food catalogue are available. The slice must be demonstrable without them.

## 3. Objective

Ship a working, testable v1 slice where a user can complete the six steps above entirely on-device in demo mode, and can complete the same steps against the local backend when an API base URL is configured — with every stored number carrying source, timestamp, unit and calculation version.

## 4. Non-goals

1. Product/barcode scanner, retail comparison, Discover tab (`docs/01` later scope).
2. Health Connect / wearable import.
3. CameraX live preview, pose estimation, rep counting, camera rep confidence UI.
4. Public release concerns: store listing, staged rollout, pricing, analytics, real account recovery, retention/deletion SLA.
5. Real authentication (password/OAuth/refresh), multi-device conflict resolution UI.
6. LLM or vision provider integration; speech input; barcode; recipe library.
7. Signed media URLs and encrypted object storage (local disk in the slice).
8. Full design-system fidelity: custom licensed fonts (Chakra Petch / Geist), screenshot tests, per-screen animation choreography, light theme.
9. Progress charts, comparison sliders, skin/hair trend inference, product recommendations, coach chat.
10. Account export/deletion, `docs/09` `/v1/accounts/*` endpoints.

---

## 5. Decisions implementation must honor

| # | Decision | Source | Consequence in code |
|---|---|---|---|
| D1 | Room is the mobile source of truth; UI reads only from Room | `docs/03`, `docs/09` | Repositories write Room first, then enqueue sync. No screen reads network directly. |
| D2 | Every write carries an idempotency key; server dedupes | `docs/09` | `Idempotency-Key` header required on all mutating endpoints; replay returns the stored response. |
| D3 | Proposals are not records | `docs/04`, `docs/09` | `meal_analyses` table separate from `meals`; analysis never contributes to totals. |
| D4 | Confirmed values are user-confirmed; AI values are `ai_estimated` | `docs/05` | `source_type` + `confidence` + `calculation_version` + `source_id` persisted on derived values. |
| D5 | Deterministic code calculates totals, energy, nutrients | `docs/03`, `docs/04` | Formulas in §7.6; no model output becomes a number. |
| D6 | Allergies and dietary exclusions are hard filters, fail closed | `docs/05` | Confirm is rejected with `422 allergen_blocked`; analysis marks blocked items. |
| D7 | Demo mode must work with no backend and no keys | `README`, user request | `DEMO_MODE` build flag + demo repository implementations + on-device deterministic analyzer. |
| D8 | No secrets in the APK | `docs/09`, user request | Base URL/token come from `local.properties`/env at build time; blank base URL forces demo mode; release build contains no token. |
| D9 | Offline log survives network loss and syncs later | `docs/06` gate, `docs/09` | `sync_state` on syncable rows; WorkManager retry; failures never delete local data. |
| D10 | User-edited values win; revision kept, not overwritten | `docs/05`, `docs/09` | `revision` int on confirmed rows; update appends revision (slice: single-device, so revision stays 1). |
| D11 | Manual path for every camera path; camera permission only at first capture | `docs/02`, `docs/05` | Meal can be entered by picking an existing photo; care check-in can be saved with a note only. |
| D12 | Low-quality care photo → retake prompt, note still saved | `docs/02` | `status = retake_suggested` with `quality.reasons`, entry persisted. |
| D13 | No diagnosis, no body judgement, no "verified workout" claims | `docs/04`, `docs/05` | Energy labelled `Estimated`; copy strings in `strings.xml` reviewed in A13. |
| D14 | Server owns cross-device confirmed history | `docs/03` | Workout/meal/care POSTs are append-only creates keyed by `client_id`. |
| D15 | One Gradle app module, packages inside | `docs/03` | `android/app` only. |
| D16 | Koin for DI (chosen over Hilt) | this spec | No annotation processor beyond Room's KSP; one `di/AppModule.kt`. |
| D17 | Dark theme only; colors from `docs/11` tokens | `docs/11` | `ui/theme/Color.kt` carries the token table verbatim. |
| D18 | System camera intent + photo picker instead of CameraX for the slice | this spec (deviation, recorded) | `ActivityResultContracts.TakePicture` for capture, `PickVisualMedia` for existing images; CameraX moves to Milestone 2. |
| D19 | Dev token auth, seeded user, single user per install | this spec | Opaque bearer token hashed with SHA-256 in `users.api_token_hash`. |
| D20 | Dev/test default database is SQLite; Postgres via `docker-compose` | this spec | SQLAlchemy 2.0 portable `Uuid`/`JSON` types; migrations proven against Postgres in CI/docker only. |

### Deliberate deviations from the docs (recorded, not silent)

| Doc says | Slice does | Why / when to upgrade |
|---|---|---|
| CameraX capture + guided overlay | System camera intent + static guide card | No CameraX dependency, no preview pipeline; upgrade in Milestone 2 when live guidance/rep counting exists. |
| Signed URLs for media | Authenticated `GET /v1/media/{id}` streaming | No object storage available; upgrade at beta. |
| Chakra Petch / Geist bundled fonts | Platform sans + monospace, token sizes kept | Font licensing/files not in repo; typography pass in design milestone. |
| Idempotency key in meal body (`docs/09` sample) | Header is authoritative; body key still accepted and echoed | Keeps `docs/09` sample representable without dual code paths. |
| Full nav incl. Discover | 5 tabs: Today, Train, Eat, Progress, Coach | Discover hidden per `docs/11`. |
| `docs/09` contract "not frozen" | Subset fixed for M1 | Additive-only changes afterwards. |

---

## 6. Repo scaffolding contract

### 6.1 Root

```text
Tapovya/
  README.md                      # edit: build/run status + demo mode note
  docker-compose.yml             # postgres only (+ optional api)
  .gitignore                     # .venv, var/, media, build/, local.properties, .env
  docs/13-milestone-1-spec.md    # this file
  docs/14-milestone-1-decisions.md  # deviations + demo-mode contract (T1)
  android/
  backend/
```

### 6.2 `backend/` (FastAPI · SQLAlchemy 2.0 · Alembic · pytest)

```text
backend/
  pyproject.toml                 # deps + pytest config
  Dockerfile                     # python:3.12-slim, uvicorn app.main:app
  .env.example                   # DATABASE_URL, TAPOVYA_DEV_TOKEN, MEDIA_ROOT, MAX_UPLOAD_BYTES
  alembic.ini
  alembic/env.py
  alembic/script.py.mako         # generated by `alembic init`
  alembic/versions/0001_initial.py
  alembic/versions/0002_workouts.py
  alembic/versions/0003_media.py
  alembic/versions/0004_meals.py
  alembic/versions/0005_care.py
  alembic/versions/0006_reviews.py
  app/__init__.py
  app/main.py                    # app factory, routers, exception handlers, startup
  app/config.py                  # pydantic-settings Settings
  app/db.py                      # engine, SessionLocal, Base, get_db
  app/errors.py                  # ApiError + handlers -> canonical envelope
  app/security.py                # bearer token -> User
  app/idempotency.py             # key store + replay
  app/models.py                  # all ORM models (one file; ~200 lines)
  app/schemas.py                 # all Pydantic models (one file)
  app/seed.py                    # dev user + fixtures
  app/fixtures/exercises.py
  app/fixtures/foods.py
  app/domain/plan.py
  app/domain/workout.py          # totals + met_v1 energy
  app/domain/nutrition.py        # nutrients_v1
  app/domain/safety.py           # allergen matching
  app/domain/photo_quality.py
  app/domain/review.py           # weekly facts + adjustments
  app/domain/storage.py          # media file write/read + sha256
  app/services/meal_analyzer.py  # Protocol + StubMealAnalyzer
  app/routers/health.py
  app/routers/profile.py
  app/routers/plans.py
  app/routers/workouts.py
  app/routers/media.py
  app/routers/meals.py
  app/routers/care.py
  app/routers/reviews.py
  tests/conftest.py
  tests/test_health.py
  tests/test_auth.py
  tests/test_idempotency.py
  tests/test_profile.py
  tests/test_plans.py
  tests/test_workouts.py
  tests/test_media.py
  tests/test_meals.py
  tests/test_allergy.py
  tests/test_care.py
  tests/test_reviews.py
  var/media/                     # gitignored runtime files
```

Dependency budget (do not add more without a task): `fastapi`, `uvicorn[standard]`, `sqlalchemy`, `alembic`, `psycopg[binary]`, `pydantic-settings`, `python-multipart`, `pytest`, `httpx`.

### 6.3 `android/` (Kotlin · Compose · Room · Koin, one module)

```text
android/
  settings.gradle.kts
  build.gradle.kts
  gradle.properties
  gradle/libs.versions.toml
  gradle/wrapper/gradle-wrapper.properties
  gradle/wrapper/gradle-wrapper.jar     # generated: `gradle wrapper`
  gradlew
  gradlew.bat
  local.properties.example              # sdk.dir, tapovya.apiBaseUrl, tapovya.apiToken
  app/build.gradle.kts
  app/proguard-rules.pro
  app/src/main/AndroidManifest.xml
  app/src/main/res/values/strings.xml
  app/src/main/res/values/themes.xml
  app/src/main/res/xml/file_paths.xml
  app/src/main/java/app/tapovya/
    TapovyaApp.kt
    MainActivity.kt
    di/AppModule.kt
    di/DemoModule.kt
    di/ApiModule.kt
    data/local/Entities.kt
    data/local/Daos.kt
    data/local/Converters.kt
    data/local/TapovyaDatabase.kt
    data/repo/Repositories.kt             # interfaces
    data/repo/DemoRepositories.kt
    data/repo/ApiRepositories.kt
    data/remote/ApiClient.kt
    data/remote/ApiDtos.kt
    data/remote/TapovyaApi.kt
    data/demo/DemoSeeder.kt
    data/demo/DemoMealAnalyzer.kt
    data/media/PhotoStore.kt
    data/sync/SyncWorker.kt
    data/sync/SyncScheduler.kt
    domain/Provenance.kt
    domain/WorkoutMath.kt
    domain/Energy.kt
    domain/Catalog.kt                     # demo foods + exercises (mirror of fixtures)
    domain/WeeklyFacts.kt
    ui/theme/Color.kt
    ui/theme/Type.kt
    ui/theme/Theme.kt
    ui/theme/Motion.kt
    ui/nav/Routes.kt
    ui/nav/TapovyaNavHost.kt
    ui/components/TapovyaCard.kt
    ui/components/ProvenanceLabel.kt
    ui/components/DemoBadge.kt
    ui/components/StateViews.kt           # loading/empty/offline/error
    ui/onboarding/OnboardingScreen.kt
    ui/onboarding/OnboardingViewModel.kt
    ui/today/TodayScreen.kt
    ui/today/TodayViewModel.kt
    ui/train/TrainScreen.kt
    ui/train/SessionScreen.kt
    ui/train/TrainViewModel.kt
    ui/train/SessionViewModel.kt
    ui/eat/EatScreen.kt
    ui/eat/MealReviewScreen.kt
    ui/eat/EatViewModel.kt
    ui/care/CareCaptureScreen.kt
    ui/care/CareViewModel.kt
    ui/progress/ProgressScreen.kt
    ui/progress/ProgressViewModel.kt
    ui/coach/CoachScreen.kt
    ui/coach/CoachViewModel.kt
  app/src/test/java/app/tapovya/
    domain/WorkoutMathTest.kt
    domain/EnergyTest.kt
    domain/WeeklyFactsTest.kt
    data/DemoRepositoryTest.kt
    data/ApiRepositoryTest.kt
    ui/OnboardingViewModelTest.kt
    ui/EatViewModelTest.kt
    ui/SessionViewModelTest.kt
```

Dependency budget: Compose BOM (ui/material3/activity-compose/navigation-compose/lifecycle-viewmodel-compose), Room (runtime, ktx, compiler via KSP), Koin (android, androidx-compose), WorkManager, kotlinx-serialization + Retrofit + OkHttp (API mode only), `androidx.exifinterface`, `junit4`, `kotlinx-coroutines-test`. No Coil, no MockK, no Hilt, no Turbine.

Build config: `minSdk 26`, `compileSdk 35`, `targetSdk 35`, Kotlin/AGP/Compose versions **pinned in `libs.versions.toml` at implementation time from current stable** (do not start on alpha). `buildConfig = true` with fields `API_BASE_URL`, `API_TOKEN`, `DEMO_MODE`.

### 6.4 `docker-compose.yml`

```yaml
services:
  db:
    image: postgres:16
    environment: [POSTGRES_USER=tapovya, POSTGRES_PASSWORD=tapovya, POSTGRES_DB=tapovya]
    ports: ["5432:5432"]
    volumes: ["tapovya_pg:/var/lib/postgresql/data"]
volumes: { tapovya_pg: {} }
```

The API service entry is optional (commented) so `pytest` and demo mode work without Docker.

---

## 7. API contract subset (v1)

### 7.1 Conventions

- Base path `/v1`; JSON UTF-8; timestamps RFC 3339 UTC with `Z`.
- Auth: `Authorization: Bearer <token>` on every endpoint except `GET /v1/health`.
- `Idempotency-Key` header (UUIDv4 string, 8–128 chars) **required** on every `POST`/`PUT`/`DELETE`. Replay with identical user+endpoint+body hash → stored status/body. Same key, different body → `409 idempotency_conflict`. Keys retained 24 h.
- Ownership: every resource lookup is scoped by `user_id`; foreign resources return `404` (not `403`) to avoid enumeration.
- Pagination: `?limit=` (default 20, max 100) + `?cursor=` opaque; responses `{ "items": [...], "next_cursor": "..." | null }`.
- Ids: server `id` (UUIDv4 string) and client `client_id` (UUIDv4 from Room) both unique per user for syncables.

### 7.2 Error envelope (single shape, all errors)

```json
{
  "error": {
    "code": "validation_error",
    "message": "Human readable summary",
    "details": [{"field": "items[0].quantity", "issue": "must be > 0"}],
    "request_id": "req_01H..."
  }
}
```

| HTTP | `code` | When |
|---|---|---|
| 400 | `bad_request` | Malformed body/JSON |
| 401 | `unauthorized` | Missing/invalid token |
| 404 | `not_found` | Unknown or not owned |
| 409 | `idempotency_conflict` | Key reused with different body |
| 409 | `conflict` | Duplicate `client_id` with different payload |
| 415 | `unsupported_media_type` | Upload not jpeg/png/webp |
| 422 | `validation_error` | Field validation |
| 422 | `allergen_blocked` | Confirm includes an item matching a user allergy |
| 422 | `unconfirmed_proposal` | Confirm references a proposal that is not `proposed`/expired |
| 413 | `payload_too_large` | Upload > 8 MB |
| 503 | `unavailable` | Analyzer not configured (never in slice) |

### 7.3 `GET /v1/health` (no auth)

`200 {"status":"ok","version":"0.1.0"}`

### 7.4 Profile

`GET /v1/profile` → `200 Profile` (`404 not_found` before onboarding)

`PUT /v1/profile` (idempotent upsert) — body = `ProfileInput`:

```json
{
  "display_name": "Alex",
  "goal": {"primary": "build_muscle", "target_sessions_per_week": 3},
  "experience": "beginner",
  "equipment": ["bodyweight", "dumbbells"],
  "session_minutes": 35,
  "dietary_preferences": ["vegetarian"],
  "allergies": [{"allergen": "peanut", "severity": "allergy"}],
  "care_focus": ["skin"],
  "body_weight_kg": null,
  "consent": {"photo_processing": true, "model_training": false}
}
```

Enums: `goal.primary ∈ {lose_fat, build_muscle, general_fitness, consistency}`; `experience ∈ {beginner, intermediate, advanced}`; `equipment[] ⊆ {bodyweight, dumbbells, bands, gym}`; `allergen ∈ {milk, egg, peanut, tree_nut, wheat, soy, fish, shellfish, sesame}`; `severity ∈ {intolerance, allergy}`; `care_focus[] ⊆ {skin, hair}`.
Validation: `session_minutes` 10–120; `target_sessions_per_week` 2–7; `dietary_preferences` free strings ≤40 chars, max 8; `body_weight_kg` 30–300 if present.

Response adds `profile_version` (int, increments) and `updated_at`. Allergies are returned as given; `consent.model_training` must be `false` in the slice (reject `true` with `validation_error`).

### 7.5 Today plan

`GET /v1/plans/today?date=YYYY-MM-DD` (date defaults to server UTC date; `404 not_found` if no profile)

```json
{
  "date": "2026-11-07",
  "workout": {
    "title": "Full body · home",
    "mode": "home",
    "duration_minutes": 35,
    "equipment": ["bodyweight", "dumbbells"],
    "exercises": [
      {"exercise_id": "ex_squat", "name": "Bodyweight squat", "sets": 3, "reps": 10,
       "target_load_kg": null, "rest_seconds": 60, "notes": null}
    ],
    "rationale": "35 minutes, home equipment, beginner volume.",
    "source_type": "ai_estimated",
    "confidence": 0.6
  },
  "care": {"area": "skin", "reminder": "One front-facing photo in daylight.", "rationale": "Weekly check-in due."},
  "meal_ideas": [{"title": "Rice, dal and greens", "note": "Confirm portions when you log it."}],
  "rationale": "Built from your goal, equipment and available time.",
  "generated_at": "2026-11-07T06:00:00Z"
}
```

Deterministic and side-effect free: same profile + date ⇒ identical payload. No plan table in the slice.

### 7.6 Workouts

`POST /v1/workouts` (Idempotency-Key required)

```json
{
  "client_id": "6f0c...",
  "mode": "home",
  "started_at": "2026-11-07T18:05:00Z",
  "ended_at": "2026-11-07T18:40:00Z",
  "notes": "felt easy",
  "sets": [
    {"exercise_id": "ex_squat", "set_index": 1, "reps": 10, "load_kg": null, "rpe": 6, "rest_seconds": 60}
  ]
}
```

Validation: `mode ∈ {gym, home, calisthenics, sport}`; 1–60 sets; `reps` 1–100; `load_kg` 0–500 or null; `rpe` 1–10 or null; `ended_at > started_at`; duration ≤ 6 h; `exercise_id` must exist in the exercise fixture.

Calculations (`calculation_version = "totals_v1"`):
- `set_count` = number of sets
- `total_reps` = Σ `reps`
- `volume_kg` = Σ (`reps` × `load_kg`) over sets with `load_kg != null` (bodyweight contributes 0)
- `duration_minutes` = round((`ended_at` − `started_at`)/60)

Energy (`calculation_version = "met_v1"`, `source_type = "ai_estimated"`):
`kcal = round(MET × 3.5 × weight_kg / 200 × duration_minutes)`, MET = gym 5.0, home 4.0, calisthenics 5.0, sport 6.0. `weight_kg` = `profile.body_weight_kg` else `75.0` (then `assumptions = ["body_weight_default_75kg"]`, `confidence = 0.3`; otherwise `0.4`). Expect ~295 kcal for 45 min gym at 75 kg.

`201 Workout`:

```json
{
  "id": "uuid", "client_id": "uuid", "mode": "home",
  "started_at": "...", "ended_at": "...", "duration_minutes": 35,
  "totals": {"set_count": 12, "total_reps": 120, "volume_kg": 2400.0},
  "energy": {"kcal": 210, "source_type": "ai_estimated", "calculation_version": "met_v1",
             "confidence": 0.4, "assumptions": []},
  "source_type": "user_confirmed",
  "created_at": "..."
}
```

`GET /v1/workouts?from=&to=` → paginated list; `from`/`to` filter on `started_at` (ISO dates, inclusive).

### 7.7 Media

`POST /v1/media` (multipart `file`; form fields `purpose=meal|care`, `width`, `height`) → `201`

```json
{"photo_id": "uuid", "purpose": "meal", "content_type": "image/jpeg",
 "bytes": 184320, "sha256": "…", "width": 1080, "height": 1440, "created_at": "…"}
```

Rules: jpeg/png/webp only (415), ≤ 8 MB (413). Same user + same sha256 ⇒ return the existing asset (media is content-addressed). Files at `MEDIA_ROOT/{user_id}/{sha256}.{ext}`; path traversal impossible because names are hex. `GET /v1/media/{photo_id}` streams bytes, owner only, `Cache-Control: private, no-store`.

### 7.8 Meals

`POST /v1/meals/analyze` (Idempotency-Key) — body `{"photo_id": "uuid"}` (photo must be owned, `purpose=meal`)

```json
{
  "analysis_id": "uuid", "photo_id": "uuid", "status": "proposed",
  "items": [
    {"analysis_item_id": "uuid", "label": "Rice", "food_id": "food_rice_cooked",
     "match_confidence": 0.62, "quantity": null, "unit": "g", "allergens": [],
     "blocked": false, "questions": ["How much rice?"]}
  ],
  "questions": ["Was oil or sauce used?"],
  "requires_confirmation": true,
  "model_version": "stub-analyzer-v1",
  "source_type": "ai_estimated",
  "safety_flags": [],
  "expires_at": "2026-11-08T18:05:00Z"
}
```

- `StubMealAnalyzer` (behind `MealAnalyzer` Protocol): picks a canned 2-item plate from `foods.py` keyed by `sha256(photo_id)` so output is deterministic; always `quantity: null`, `match_confidence` in 0.5–0.7, at least one question.
- If a candidate food's `allergens` intersects the profile allergies → that item gets `blocked: true`, `safety_flags: ["allergen:<name>"]`, and a question telling the user to check the label.
- Unknown-looking item: `food_id: null`, `nutrients: null`, `questions: ["Which food is this? Pick one or remove it."]`.
- Proposals expire after 24 h; expired confirm → `422 unconfirmed_proposal`.
- Analysis has one persisted side effect only: the `meal_analyses` row.

`POST /v1/meals` (confirm; Idempotency-Key)

```json
{
  "analysis_id": "uuid",
  "client_id": "uuid",
  "eaten_at": "2026-11-07T13:10:00Z",
  "leftovers": "none",
  "items": [
    {"analysis_item_id": "uuid", "food_id": "food_rice_cooked", "quantity": 150,
     "unit": "g", "preparation_notes": "cooked with 1 tsp oil"}
  ]
}
```

Validation: analysis owned + `status=proposed` + not expired; `items` 1–20; every `food_id` must exist in the food fixture; `quantity` 1–2000; `unit ∈ {g, ml, piece, serving}`; `preparation_notes` ≤ 200 chars; `eaten_at` within ±7 days.

Allergen check (fail closed): if any confirmed item's food allergens intersect profile allergies → `422 allergen_blocked`, `details[].field = "items[i].food_id"`, nothing persisted.

Nutrients (`nutrients_v1`): `value = per_100g × quantity_g / 100` for `unit=g|ml`; for `piece|serving` use the fixture's `serving_g`. `kcal` rounded to int, macros to 1 dp. Stored per item with `nutrient_source = "catalogue:<food_id>@1"`.

`201 Meal`:

```json
{
  "id": "uuid", "client_id": "uuid", "analysis_id": "uuid", "photo_id": "uuid",
  "eaten_at": "...",
  "items": [{"id": "uuid", "food_id": "food_rice_cooked", "label": "Rice",
             "quantity": 150, "unit": "g", "kcal": 195, "protein_g": 4.1,
             "carbs_g": 42.0, "fat_g": 0.4, "allergens": [],
             "source_type": "user_confirmed"}],
  "totals": {"kcal": 520, "protein_g": 24.0, "carbs_g": 61.0, "fat_g": 19.5},
  "source_type": "user_confirmed",
  "calculation_version": "nutrients_v1",
  "created_at": "..."
}
```

`GET /v1/meals?date=YYYY-MM-DD` → paginated; `GET /v1/meals/{id}`.

### 7.9 Care check-ins

`POST /v1/care-checkins` (Idempotency-Key)

```json
{
  "client_id": "uuid",
  "area": "skin",
  "photo_ids": ["uuid"],
  "captured_at": "2026-11-07T08:20:00Z",
  "capture_metadata": {"angle": "front", "lighting": "daylight", "quality": "good"},
  "notes": "slightly dry on the cheeks",
  "products_used": [{"name": "Ceramide moisturiser", "started_on": "2026-10-20"}]
}
```

Validation: `area ∈ {skin, hair}`; `angle ∈ {front, left, right, scalp_top}`; `lighting ∈ {daylight, indoor, low}`; `quality ∈ {good, low}`; 0–3 photos, each owned and `purpose=care`; `notes` ≤ 500; `products_used` ≤ 5.

Quality gate (`photo_quality.py`, metadata-driven, no CV): `low` if client sent `quality=low`, `lighting=low`, or any photo has `min(width,height) < 480`. Response `201`:

```json
{"id": "uuid", "client_id": "uuid", "area": "skin",
 "status": "retake_suggested",
 "quality": {"level": "low", "reasons": ["lighting_low", "resolution_low"]},
 "photo_ids": ["uuid"], "notes": "...", "captured_at": "...",
 "source_type": "camera_observed", "created_at": "..."}
```

`status ∈ {saved, retake_suggested}` — both persist. `GET /v1/care-checkins?area=&limit=`, `DELETE /v1/care-checkins/{id}` (idempotent, 204).

### 7.10 Weekly review

`GET /v1/reviews/weekly?week_start=YYYY-MM-DD` (defaults to current ISO week's Monday; any date is snapped to its Monday; `week_end = week_start + 6`)

```json
{
  "week_start": "2026-11-02", "week_end": "2026-11-08",
  "facts": {"workouts_planned": 3, "workouts_completed": 2, "workout_minutes": 85,
            "volume_kg": 4200.0, "meals_confirmed": 6, "avg_daily_kcal": 1980,
            "care_checkins": 1, "days_logged": 4},
  "provenance": {"workouts_completed": "user_confirmed",
                 "avg_daily_kcal": "catalogue_estimate",
                 "care_checkins": "camera_observed"},
  "adjustments": [{"id": "adj_training_frequency", "type": "training_frequency",
                   "summary": "Keep 3 sessions next week; no increase after a missed session.",
                   "requires_confirmation": true}],
  "coach_note": "Two of three sessions done. One care check-in saved.",
  "generated_at": "..."
}
```

Deterministic rules (`review.py`): `avg_daily_kcal = round(Σ meal kcal / max(1, distinct meal days))`; `days_logged` = distinct dates with any workout/meal/care. Adjustments: completed < planned → hold frequency; completed ≥ planned → "+1 set on one exercise if RPE ≤ 7"; meals = 0 → "confirm one meal"; care = 0 → "one care check-in" (`adj_care_cadence`); otherwise none. Max 2 adjustments.

`POST /v1/reviews/weekly/{week_start}/feedback` (Idempotency-Key): `{"adjustment_id": "adj_…", "decision": "accept|decline", "reason": null}` → `200 {"recorded": true}`; stores in `review_feedback` (unique per user+week+adjustment, replay returns same body).

---

## 8. Backend domain details

### 8.1 Models (SQLAlchemy, all `user_id`-scoped)

| Table | Key columns |
|---|---|
| `users` | `id`, `email`, `display_name`, `api_token_hash`, `created_at` |
| `profiles` | `user_id` PK/FK, `goal_primary`, `target_sessions_per_week`, `experience`, `equipment` (JSON), `session_minutes`, `dietary_preferences` (JSON), `allergies` (JSON `[{"allergen","severity"}]`), `care_focus` (JSON), `body_weight_kg`, `consent` (JSON), `profile_version`, `updated_at` |
| `idempotency_keys` | `user_id`, `key`, `endpoint`, `request_hash`, `status_code`, `response_json`, `created_at`; unique (`user_id`,`key`) |
| `media_assets` | `id`, `user_id`, `purpose`, `content_type`, `bytes`, `sha256`, `width`, `height`, `created_at`; unique (`user_id`,`sha256`) |
| `workouts` | `id`, `user_id`, `client_id` (unique per user), `mode`, `started_at`, `ended_at`, `notes`, `duration_minutes`, `set_count`, `total_reps`, `volume_kg`, `energy_kcal`, `energy_confidence`, `energy_calculation_version`, `energy_assumptions` (JSON), `source_type`, `revision`, `created_at` |
| `workout_sets` | `id`, `workout_id`, `exercise_id`, `set_index`, `reps`, `load_kg`, `rpe`, `rest_seconds` |
| `meal_analyses` | `id`, `user_id`, `photo_id`, `status` (`proposed|confirmed|expired`), `model_version`, `items` (JSON), `questions` (JSON), `safety_flags` (JSON), `created_at`, `expires_at` |
| `meals` | `id`, `user_id`, `client_id` (unique per user), `analysis_id`, `photo_id`, `eaten_at`, `leftovers`, `kcal`, `protein_g`, `carbs_g`, `fat_g`, `source_type`, `calculation_version`, `revision`, `created_at` |
| `meal_items` | `id`, `meal_id`, `food_id`, `label`, `quantity`, `unit`, `preparation_notes`, `kcal`, `protein_g`, `carbs_g`, `fat_g`, `allergens` (JSON), `nutrient_source`, `source_type` |
| `care_checkins` | `id`, `user_id`, `client_id` (unique per user), `area`, `status`, `quality_level`, `quality_reasons` (JSON), `notes`, `captured_at`, `capture_metadata` (JSON), `products_used` (JSON), `source_type`, `created_at` |
| `care_checkin_photos` | `care_checkin_id`, `photo_id` (composite PK) |
| `review_feedback` | `id`, `user_id`, `week_start`, `adjustment_id`, `decision`, `reason`, `created_at`; unique (`user_id`,`week_start`,`adjustment_id`) |

All derived numeric columns are `NOT NULL` where computed. `media_assets.width/height` come from upload form fields; they are used for the care quality gate only, never for nutrition or energy.

### 8.2 Fixtures (no external data)

- 12 exercises: `ex_squat`, `ex_pushup_incline`, `ex_row_band`, `ex_lunge_reverse`, `ex_plank`, `ex_deadlift_db`, `ex_press_db`, `ex_hip_thrust`, `ex_curl_db`, `ex_calf_raise`, `ex_bird_dog`, `ex_march`.
- 10 foods with `id, label, per_100g{kcal,protein_g,carbs_g,fat_g}, serving_g, allergens[], source="fixture"`: rice, roti, dal, mixed_veg_curry, paneer, egg, chicken_curry, oats, banana, curd. Include peanut in exactly one food (`food_peanut_chutney`) so the allergen test has a real target.
- Every food label used in UI shows `Source: fixture` and nutrients are `catalogue_estimate`.

### 8.3 Seed

`python -m app.seed` creates the dev user (`demo@tapovya.local`) with `api_token_hash = sha256(TAPOVYA_DEV_TOKEN)` and no profile (onboarding is part of the gate). Idempotent: re-running does not duplicate.

---

## 9. Android behavior

### 9.1 Mode selection (no secrets in APK)

`RuntimeMode = DEMO if (BuildConfig.DEMO_MODE || BuildConfig.API_BASE_URL.isBlank()) else API`, resolved once in `TapovyaApp` and bound in Koin.

`app/build.gradle.kts`:

```kotlin
val apiBaseUrl = (project.findProperty("tapovya.apiBaseUrl") as String?).orEmpty()
val apiToken = (project.findProperty("tapovya.apiToken") as String?).orEmpty()
buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
buildConfigField("String", "API_TOKEN", "\"$apiToken\"")
buildConfigField("boolean", "DEMO_MODE", (project.findProperty("tapovya.demoMode") ?: "true").toString())
```

- Defaults: demo mode, blank URL, blank token ⇒ APK contains no endpoint or credential.
- `local.properties` (gitignored) supplies `tapovya.apiBaseUrl=http://10.0.2.2:8000` + `tapovya.apiToken=...` for API-mode development only.
- Release build type forces `DEMO_MODE=false` and **never** injects a token (token wiring is Milestone 2 auth); release builds are out of scope for this slice.

### 9.2 Room schema (version 1, no migrations)

| Entity | Columns (syncable ones marked `s`) |
|---|---|
| `ProfileEntity` (id=1) | displayName, goalPrimary, targetSessions, experience, equipmentCsv, sessionMinutes, dietaryCsv, allergiesJson, careFocusCsv, bodyWeightKg?, consentJson, onboarded, updatedAt |
| `WorkoutEntity` | clientId (PK), serverId?, mode, startedAt, endedAt, notes?, durationMinutes, setCount, totalReps, volumeKg, energyKcal, energyConfidence, energySource, energyCalcVersion, energyAssumptionsCsv, sourceType, syncState, lastError?, createdAt |
| `WorkoutSetEntity` | id (PK, auto), workoutClientId (FK, index), exerciseId, setIndex, reps, loadKg?, rpe?, restSeconds |
| `MealEntity` | clientId (PK), serverId?, analysisId?, photoPath?, eatenAt, kcal, proteinG, carbsG, fatG, sourceType, calculationVersion, syncState, lastError?, createdAt |
| `MealItemEntity` | id (PK, auto), mealClientId (FK, index), foodId, label, quantity, unit, preparationNotes?, kcal, proteinG, carbsG, fatG, allergensCsv, nutrientSource, sourceType |
| `CareCheckinEntity` | clientId (PK), serverId?, area, status, qualityLevel, qualityReasonsCsv, notes?, capturedAt, angle, lighting, photoPath?, syncState, lastError?, createdAt |

`syncState ∈ {PENDING, SYNCED, FAILED}` is set on every syncable row. Summary columns (`volumeKg`, totals) are **written by the same domain function** the backend mirrors, never recomputed ad hoc in UI code.

DAOs: `ProfileDao`, `WorkoutDao` (`upsert`, `observeRecent`, `observeBetween`, `pending`), `MealDao` (same + `observeForDate`), `CareDao`, all suspend or `Flow`. Database exposes `withTransaction` for workout+sets and meal+items.

### 9.3 Demo mode (no backend, no keys)

- **Seeded in Room at first launch:** nothing user-owned. Catalogs live in code (`domain/Catalog.kt`). A `DEMO` badge appears on Today; no profile exists until onboarding completes.
- **Demo plan:** `DemoPlanBuilder` mirrors backend `plan.py` (same exercise fixtures, same variant selection by `date.toEpochDay() % 2`) and returns the same shape as `/v1/plans/today`.
- **Demo meal analysis:** `DemoMealAnalyzer` mirrors `StubMealAnalyzer` using the photo file's sha256 (already computed by `PhotoStore`); returns 2 candidates, at least one question, `model_version = "demo-analyzer-v1"`, `source_type = "ai_estimated"`.
- **Demo care quality:** from decoded dimensions (`min(w,h) < 480` → low) plus the chosen lighting value.
- **Demo weekly review:** `WeeklyFacts.from(room)` + the same adjustment rules as `review.py`.
- **Persisted in Room:** profile, workouts+sets, meals+items, care check-ins, photo file paths. Nothing is uploaded; `syncState` stays `PENDING` and no `SyncWorker` is scheduled.
- **Labelled clearly:** persistent `DEMO` chip in the Today header; every record card shows a provenance label (`You logged`, `Estimated`, `Camera photo`). The slice has no settings toggle, so the label is always visible.

### 9.4 API mode

Thin Retrofit client with `Authorization` + `Idempotency-Key` interceptor (key = row `clientId`), `kotlinx-serialization` converter, 10 s timeouts. Repositories: write Room → call API → on success set `serverId` + `SYNCED`; on `IOException` leave `PENDING` and schedule `SyncWorker`; on 4xx set `FAILED` with `last_error` (data kept, UI shows "Couldn't sync — saved on device").

---

## 10. Requirement list

| ID | Requirement |
|---|---|
| R1 | Onboarding collects goal, experience, equipment, session length, dietary prefs, allergies, care focus; every step skippable except goal; no permission prompt. |
| R2 | Today shows today's plan (workout, meal idea, care reminder) from the local repository, with provenance labels and a demo badge in demo mode. |
| R3 | Train shows the planned workout; a session can be started, sets logged (reps/load/RPE), and finished offline; the saved workout appears immediately in Today/Progress. |
| R4 | Finishing a workout computes duration, sets, reps, volume and an estimated-kcal value labelled `Estimated`, with `met_v1`. |
| R5 | Eat captures or picks a photo, requests analysis, shows editable candidate items with questions, and previews nutrients before saving. |
| R6 | Nothing updates daily totals before the user confirms; unknown food cannot be saved without choosing a catalog entry. |
| R7 | Confirming a meal containing a profile allergen is blocked with a clear message; nothing is persisted. |
| R8 | Care screen shows a guided capture card (angle/lighting), captures one photo, records notes, and warns on low quality while still saving. |
| R9 | Progress shows this week's workouts, minutes, meals, and care check-ins computed from Room, each with provenance. |
| R10 | Coach shows the weekly review facts, up to 2 proposed adjustments with Why/What changes, Accept/Decline persisted locally (and server-side in API mode). |
| R11 | All confirmed records persist across process death and airplane mode. |
| R12 | Records created while offline sync exactly once when the network returns (API mode). |
| R13 | Copy avoids diagnosis, body judgement, and certainty claims; energy is "estimated". |
| R14 | No API key, token, or base URL ships in the default (demo) build. |

---

## 11. Serialized task list

Each task = one developer session, ≤ ~8 files. **B\* = backend, A\* = Android, T\* = docs/infra.** Dependencies must be complete before starting.

### Phase 1 — foundation

| ID | Task | Depends | Files | Done when | Validation |
|---|---|---|---|---|---|
| T1 | Repo scaffolding, compose, docs-of-record | — | `.gitignore`, `docker-compose.yml`, `backend/Dockerfile`, `backend/.env.example`, `docs/14-milestone-1-decisions.md`, `README.md` (edit) | Repo layout matches §6; deviations table copied into `docs/14` | `docker compose config` |
| B1 | Backend app skeleton, config, errors, health | T1 | `backend/pyproject.toml`, `app/__init__.py`, `app/main.py`, `app/config.py`, `app/db.py`, `app/errors.py`, `tests/conftest.py`, `tests/test_health.py` | `/v1/health` 200; `ApiError` + unknown route return the §7.2 envelope with `request_id` | `cd backend; pytest -q` |
| B2 | Models, token auth, idempotency dependency | B1 | `app/models.py`, `app/security.py`, `app/idempotency.py`, `app/deps.py`, `tests/test_auth.py`, `tests/test_idempotency.py` | 401 on missing/bad token; replay returns stored body; body mismatch → 409 | `pytest -q tests/test_auth.py tests/test_idempotency.py` |
| A1 | Gradle scaffold, wrapper, manifest, build fields | T1 | `android/settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml` (+ generated `gradlew*`, wrapper jar, `local.properties.example`) | `assembleDebug` on an empty app; BuildConfig exposes the 3 fields | `cd android; .\gradlew.bat :app:assembleDebug` (needs JDK 17 + Android SDK) |
| A2 | Theme, motion tokens, app shell, 5-tab nav | A1 | `MainActivity.kt`, `TapovyaApp.kt`, `ui/theme/{Color,Type,Theme,Motion}.kt`, `ui/nav/{Routes,TapovyaNavHost}.kt` | App launches dark, 5 tabs navigate, tab state preserved | `.\gradlew.bat :app:assembleDebug` + manual launch |

### Phase 2 — data + read path

| ID | Task | Depends | Files | Done when | Validation |
|---|---|---|---|---|---|
| B3 | Profile endpoint + seed + Alembic baseline | B2 | `app/schemas.py`, `app/routers/profile.py`, `alembic/env.py` (generated then edited), `alembic/versions/0001_initial.py`, `app/seed.py`, `tests/test_profile.py` | GET 404 before onboarding; PUT upsert bumps `profile_version`; seed idempotent; migration applies to SQLite and Postgres | `pytest -q tests/test_profile.py`; `alembic upgrade head` |
| B4 | Exercise/food fixtures + plan generation | B3 | `app/fixtures/__init__.py`, `app/fixtures/exercises.py`, `app/domain/plan.py`, `app/routers/plans.py`, `tests/test_plans.py` | Plan deterministic for same profile+date; duration ≤ `session_minutes`; mode respects equipment | `pytest -q tests/test_plans.py` |
| A3 | Domain math + catalogs + weekly facts | A2 | `domain/{Provenance,WorkoutMath,Energy,Catalog,WeeklyFacts}.kt`, `test/.../WorkoutMathTest.kt`, `EnergyTest.kt`, `WeeklyFactsTest.kt` | Tests pin §7.6 formulas and fixture parity with backend | `.\gradlew.bat :app:testDebugUnitTest` |
| A4 | Room + DAOs + database + Koin wiring | A2 | `data/local/{Entities,Daos,Converters,TapovyaDatabase}.kt`, `di/AppModule.kt` | In-memory DB round-trips every entity; DI graph resolves in demo mode | `.\gradlew.bat :app:testDebugUnitTest` |
| A5 | Repository interfaces + demo implementations + demo analyzer | A3, A4 | `data/repo/Repositories.kt`, `data/repo/DemoRepositories.kt`, `data/demo/{DemoSeeder,DemoMealAnalyzer}.kt`, `di/DemoModule.kt`, `test/.../DemoRepositoryTest.kt` | Demo repo writes Room, returns plan/analysis/review; no network on the demo path | `.\gradlew.bat :app:testDebugUnitTest` |
| B5 | Workouts create/list + totals + energy | B4 | `app/models.py` (edit), `app/schemas.py` (edit), `app/domain/workout.py`, `app/routers/workouts.py`, `alembic/versions/0002_workouts.py`, `tests/test_workouts.py` | 201 with totals/energy; replay by key and by `client_id` returns one row; validation errors 422 | `pytest -q tests/test_workouts.py` |

### Phase 3 — capture + confirmation

| ID | Task | Depends | Files | Done when | Validation |
|---|---|---|---|---|---|
| A6 | Onboarding (3 steps, skippable) | A2, A5 | `ui/onboarding/{OnboardingScreen,OnboardingViewModel}.kt`, `ui/nav/TapovyaNavHost.kt` (edit), `test/.../OnboardingViewModelTest.kt` | Profile saved to Room; relaunch skips onboarding; no permission dialog | `.\gradlew.bat :app:testDebugUnitTest` |
| A7 | Today screen + cards + provenance/demo labels | A5, A6 | `ui/today/{TodayScreen,TodayViewModel}.kt`, `ui/components/{TapovyaCard,ProvenanceLabel,DemoBadge}.kt`, `ui/components/StateViews.kt` | Today shows plan from Room, demo chip, offline state; no crash with empty profile | `.\gradlew.bat :app:testDebugUnitTest` + manual |
| A8 | Train + session logging + save offline | A5, A7 | `ui/train/{TrainScreen,SessionScreen,TrainViewModel,SessionViewModel}.kt`, `test/.../SessionViewModelTest.kt`, `ui/nav/TapovyaNavHost.kt` (edit) | Start/finish writes workout+sets; totals match `WorkoutMath`; survives kill; source labels correct | `.\gradlew.bat :app:testDebugUnitTest` |
| B6 | Media upload/serve + storage | B3 | `app/models.py` (edit), `app/domain/storage.py`, `app/routers/media.py`, `alembic/versions/0003_media.py`, `tests/test_media.py`, `.gitignore` (var/media) | Upload → 201; re-upload same bytes → same id; cross-user read → 404; >8 MB → 413; `.txt` → 415 | `pytest -q tests/test_media.py` |
| B7a | Nutrition + allergen safety + food fixtures | B4 | `app/fixtures/foods.py`, `app/domain/nutrition.py`, `app/domain/safety.py`, `tests/test_allergy.py` | Tests cover `nutrients_v1` and allergen intersection; matching is case/whitespace-insensitive | `pytest -q tests/test_allergy.py` |
| B7b | Meal analyze + confirm | B5, B6, B7a | `app/services/meal_analyzer.py`, `app/routers/meals.py`, `app/models.py` (edit), `app/schemas.py` (edit), `alembic/versions/0004_meals.py`, `tests/test_meals.py` | Analysis deterministic and never totals; confirm computes nutrients; blocked allergen → 422; unknown food → 422; expired proposal → 422 | `pytest -q tests/test_meals.py tests/test_allergy.py` |
| A9 | Eat: capture/pick, analysis, review, confirm | A5, A7 | `ui/eat/{EatScreen,MealReviewScreen,EatViewModel}.kt`, `data/media/PhotoStore.kt`, `test/.../EatViewModelTest.kt` | Totals unchanged until Save; edit quantity updates preview; unknown item requires a choice | `.\gradlew.bat :app:testDebugUnitTest` |
| B8 | Care check-ins | B6 | `app/models.py` (edit), `app/domain/photo_quality.py`, `app/routers/care.py`, `alembic/versions/0005_care.py`, `tests/test_care.py` | Low quality → 201 `retake_suggested` with reasons and note kept; delete 204 twice | `pytest -q tests/test_care.py` |
| A10 | Care guided capture + save | A7, A9 | `ui/care/{CareCaptureScreen,CareViewModel}.kt`, `app/src/main/res/xml/file_paths.xml`, `AndroidManifest.xml` (edit), `PhotoStore.kt` (edit) | Guide card → capture → quality result → note saved; camera-denied path saves a note | `.\gradlew.bat :app:assembleDebug` + manual |

### Phase 4 — review, sync, closure

| ID | Task | Depends | Files | Done when | Validation |
|---|---|---|---|---|---|
| B9 | Weekly review + feedback | B5, B7b, B8 | `app/domain/review.py`, `app/routers/reviews.py`, `app/models.py` (edit), `alembic/versions/0006_reviews.py`, `tests/test_reviews.py` | Facts match seeded records; Monday snapping; ≤2 adjustments; accept recorded once | `pytest -q tests/test_reviews.py` |
| A11 | Progress + Coach weekly review | A5, A7, A8, A9 | `ui/progress/{ProgressScreen,ProgressViewModel}.kt`, `ui/coach/{CoachScreen,CoachViewModel}.kt`, `ui/nav/TapovyaNavHost.kt` (edit) | Progress numbers match Room; Coach shows review + accept/decline persisted | `.\gradlew.bat :app:testDebugUnitTest` |
| A12 | API client + sync worker (P2, not gate-blocking) | A5, A8, A9 | `data/remote/{ApiClient,ApiDtos,TapovyaApi}.kt`, `data/repo/ApiRepositories.kt`, `data/sync/{SyncWorker,SyncScheduler}.kt`, `di/ApiModule.kt`, `test/.../ApiRepositoryTest.kt` | API mode writes Room then syncs; offline leaves PENDING; 4xx marks FAILED without data loss | `.\gradlew.bat :app:testDebugUnitTest` |
| A13 | Copy/a11y/demo-label audit + docs close-out | all A | `res/values/strings.xml`, `ui/components/*` (touch targets, TalkBack), `README.md` (edit) | No diagnostic/certainty copy; 48dp targets; demo chip and provenance labels on every record surface; README lists run commands | manual checklist §13 |

**P2** = optional for the Milestone 1 acceptance gate but required to prove the sync contract. If time-boxed, land A12 after the gate and record it in `docs/14`.

---

## 12. Test plan

### 12.1 Backend (`backend/tests`, pytest + SQLite file DB from `create_all`)

| Test file | Cases |
|---|---|
| `test_auth.py` | no token → 401; bad token → 401; valid token → 200; user B GET of user A's workout/meal/care → 404 |
| `test_idempotency.py` | replay same key+body → same status/body, one row; same key+different body → 409; keys are per-user and per-endpoint |
| `test_profile.py` | 404 before onboarding; PUT creates then bumps version; invalid enum/limits → 422; `model_training=true` rejected |
| `test_plans.py` | determinism; mode selection by equipment; duration bound; exercise ids exist |
| `test_workouts.py` | totals math; energy range 260–330 for 45 min gym @75 kg; `ended_at <= started_at` → 422; 0 sets → 422; duplicate `client_id` different payload → 409; energy `source_type == ai_estimated` |
| `test_media.py` | upload/re-read; dedupe by sha256; 415/413; cross-user 404; file lands under `MEDIA_ROOT/<user_id>` |
| `test_meals.py` | analysis deterministic; analysis creates no meal; confirm computes nutrients (rice 150 g → 195 kcal); quantity bounds; unknown `food_id` → 422; expired analysis → 422; replay confirm → one meal |
| `test_allergy.py` | profile allergen → analysis `blocked` + confirm `422 allergen_blocked` and zero meals; `severity=intolerance` also blocks (fail closed); non-allergen food passes |
| `test_care.py` | saved vs `retake_suggested`; `resolution_low` for small images; notes retained; delete idempotent; cross-user 404 |
| `test_reviews.py` | facts from seeded records; `avg_daily_kcal` divides by distinct meal days; adjustments ≤2 and deterministic; feedback replay returns `recorded:true` once |

Commands (PowerShell, from repo root):

```powershell
cd backend
py -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
pytest -q                                            # full slice suite
pytest -q tests/test_meals.py tests/test_allergy.py  # focused
```

Postgres path (optional, verifies migrations):

```powershell
docker compose up -d db
$env:DATABASE_URL="postgresql+psycopg://tapovya:tapovya@localhost:5432/tapovya"
.\.venv\Scripts\alembic upgrade head
python -m app.seed
```

### 12.2 Android unit tests (JVM, `:app:testDebugUnitTest`)

| Test | Cases |
|---|---|
| `WorkoutMathTest` | empty sets → zeros; bodyweight sets add reps but 0 volume; mixed sets sum volume; set count; duration rounding (90 s → 2 min) |
| `EnergyTest` | 45 min gym @75 kg = 295 ± 1; missing weight → 75 kg default + assumption + confidence 0.3; MET per mode; negative duration rejected |
| `WeeklyFactsTest` | two workouts + one meal day → counts/minutes/avg-kcal; no meal → avg 0; care count; adjustment rules (hold vs +1 set vs none) |
| `DemoRepositoryTest` | save workout offline → Room row `PENDING`, totals equal `WorkoutMath`; meal confirm writes meal+items; profile survives a new repository over the same DB |
| `EatViewModelTest` | `Loading → Review` progression; totals unchanged before confirm; blocked item → error state + confirm disabled; unknown item without food → validation error state |
| `SessionViewModelTest` | add/remove set updates totals; finish produces exactly one workout row on double-tap; offline-save state visible |
| `OnboardingViewModelTest` | step navigation; goal required; skip leaves optional fields null; save → profile persisted and nav to Today |
| `ApiRepositoryTest` (P2) | 201 → `SYNCED` + `serverId`; `IOException` → `PENDING` + worker scheduled; 422 → `FAILED` with error, row retained |

```powershell
cd android
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
# optional, needs device/emulator:
.\gradlew.bat :app:installDebug
```

Verification environment on this Windows machine (probed 2026-11-07): `assembleDebug`/unit tests require **JDK 21** — Temurin 25 is the ambient `JAVA_HOME` and JDK 17 is absent, so `$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"` must be set before `gradlew.bat`. The Android SDK **is installed** at `D:\Dev\AndroidSdk` (platforms `android-36`, build-tools 34/35/36, licences accepted); the `%LOCALAPPDATA%\Android\Sdk` junction is dead, so `local.properties` must use `sdk.dir=D:\\Dev\\AndroidSdk`. Gradle wrapper generation was verified offline against cached Gradle 8.11.1/8.14; `gradle-wrapper.jar` must be generated by `gradle wrapper` and never hand-authored. Local Python is 3.14.7 (pytest/fastapi/sqlalchemy/alembic installed, PyPI reachable) while the container image stays `python:3.12-slim`. Docker CLI 29.6.2 works but the engine is down, so only `docker compose config` is verifiable; `up -d db`/`alembic upgrade head` on Postgres must be reported as `not_run`.

---

## 13. Acceptance checklist (gate)

| # | Gate | Pass criteria (observable) | How to check |
|---|---|---|---|
| G1 | Launches in demo mode | Fresh install, no API URL/token, airplane mode: app opens to Onboarding → Today without crash or network error; persistent `DEMO` chip visible; `adb logcat \| Select-String "OkHttp"` shows no requests | install → relaunch → screenshots |
| G2 | Onboarding | Three steps; goal required, others skippable; no camera permission dialog; profile persists after force-stop | `adb shell am force-stop app.tapovya` then relaunch |
| G3 | Log workout | Today → Train → Start → log 3 sets → Finish: workout card shows "Done", Progress increments by 1, duration/sets/volume match entered values, energy labelled `Estimated` | do it, force-stop, relaunch, values still present |
| G4 | Add and confirm meal | Photo/pick → analysis shows 2 editable items + at least one question + `Estimated` → edit quantity → preview kcal → Save: totals appear once and only after Save; allergen item shows blocked and cannot be saved; unknown item cannot be saved without a catalog choice | double-tap Save → exactly one meal row; count in Progress |
| G5 | Add care entry | Today care card → guide card (angle/lighting) → capture → quality line → note → Save: entry appears with `Camera photo` label; low lighting or a tiny photo → retake prompt shown **and** entry saved | verify in Progress count and after relaunch |
| G6 | Weekly progress | Progress shows week's workouts/minutes/meals/care counts equal to what was logged, each with provenance; Coach shows facts + ≤2 adjustments with Why/What changes; Accept persists after relaunch | cross-check against manual count; relaunch |
| G7 | API mode (P2) | With `tapovya.apiBaseUrl` set and backend running: same six steps succeed; killing the network mid-save leaves `Pending` and the record appears; on reconnect the server has exactly one copy | `curl` the backend list endpoints; compare counts |
| G8 | No secrets / no false claims | `Select-String -Path android -Pattern "sk-|AIza|Bearer [A-Za-z0-9]{20,}"` returns nothing in the demo build; energy copy says "Estimated"; no diagnostic claims in `strings.xml` | grep + copy review |

---

## 14. Auto-forecast

- `estimated_scope`: **large** (>400 lines; ~40 backend + ~60 Android files)
- `affected_files`: new `backend/` (~40), new `android/` (~60 incl. generated wrapper), root (`docker-compose.yml`, `.gitignore`, `README.md`), `docs/13`, `docs/14`
- `suggested_phases` (bounded handoffs, in order):
  1. **Foundation** — T1, B1, B2, A1, A2 (build boots; auth + idempotency proven)
  2. **Read path** — B3, B4, A3, A4, A5, B5 (profile/plan/workout math on both sides)
  3. **Capture + confirm** — A6, A7, A8, B6, B7a, B7b, A9, B8, A10 (the six-step loop closes in demo mode; gates G1–G6 are runnable here)
  4. **Review + sync + close-out** — B9, A11, A12, A13 (weekly review, API mode, copy audit)

---

## 15. Risks and unknowns

| Risk | Impact | Mitigation / trigger to revisit |
|---|---|---|
| Android toolchain constraints (JDK 25 ambient, JDK 17 absent; SDK at a non-default path) | A\* tasks fail to start unless pinned | **Verified 2026-11-07:** pin `JAVA_HOME` to JDK 21 (`C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`) and `sdk.dir` to `D:\Dev\AndroidSdk` (android-36, build-tools 34/35/36, licences accepted). Wrapper generation verified offline with cached Gradle 8.11.1/8.14. If either pin is dropped, report `not_run` with the exact missing prerequisite — never claim an Android pass without `assembleDebug` output. |
| Gradle wrapper jar cannot be authored as text | build won't start | Generate with local Gradle or copy from a trusted project; do not fabricate the binary |
| CameraX deferred to system camera intent | weaker capture guidance; EXIF rotation | EXIF orientation applied in `PhotoStore`; upgrade path recorded in `docs/14` |
| Two implementations of energy/totals (Kotlin + Python) | drift | Identical formulas in §7.6 pinned by both suites; any change updates both |
| SQLite dev vs Postgres prod | type/behaviour drift | Portable SQLAlchemy types; migrations verified against Postgres in docker; no SQLite-only SQL |
| No real auth | API mode is dev-only | Token from `local.properties`, never in the default build; real auth is Milestone 2 |
| Media on local disk, unencrypted, no signed URLs | not launch-safe | Documented non-goal; revisit before beta |
| Client-supplied `width/height` in the care quality gate | spoofable quality signal | Accepted: quality is advisory, never clinical, and never presented as measured |
| Fixture foods may not match a chosen launch market | catalogue + nutrient rework | Fixtures isolated in `fixtures/foods.py` + `Catalog.kt`; swapping is a data change, not a refactor |
| Licensed fonts absent | visual mismatch with `docs/11` | Platform fonts + exact token sizes/colors; typography pass after the slice |
| No shared API schema codegen | Android DTO drift | Contract fixed in §7; repository tests assert field names; add codegen past ~15 endpoints |
| Deterministic weekly review feels thin | user perceives no "AI coach" | Accepted for M1; wording attributes rules to logs, `requires_confirmation` keeps it a proposal |

### Blocking questions

**None.** Each has a safe default recorded above:

1. Launch market / food catalogue → fixtures labelled `source=fixture`, English copy.
2. Auth mechanism → seeded dev bearer token, dev-only.
3. Camera stack → system intent for the slice.
4. Custom fonts → platform fonts.
5. Postgres for local dev → SQLite default, Postgres via compose.

---

## 16. Task Contract

- `objective`: A working vertical slice (§3) implemented in `backend/` and `android/`, with the six-step loop runnable in demo mode and against the local API, every stored number provenance-tagged.
- `success_criteria`: §13 G1–G6 and G8 pass; §12.1 backend suite green; §12.2 Android unit suite green or `not_run` with the missing SDK prerequisite stated; `alembic upgrade head` applies on Postgres; no secrets in the demo APK.
- `non_goals`: §4 (no scanner, Health Connect, pose counting, public release, LLM integration, signed URLs, export/deletion).
- `assumptions`: fixture catalogues are acceptable; deterministic stub analyzer is acceptable analysis; system camera intent is acceptable capture; one seeded user per install; dark theme only.
- `open_questions`: none (defaults recorded in §5 and §15).
- `accepted_tradeoffs`: two mirrored implementations of totals/energy/nutrient math; client-declared image dimensions for the care quality gate; SQLite for local/tests; no real auth; media on local disk; fonts not bundled; API mode (A12) may land after the gate.
- `validation`: `pytest -q`, `alembic upgrade head`, `.\gradlew.bat :app:testDebugUnitTest`, `.\gradlew.bat :app:assembleDebug`, manual gate script §13, secret grep G8.
- `ask_abort_triggers`: Android SDK/JDK missing (report and continue backend); any temptation to add an AI provider, CameraX, Hilt, signed URLs, or a new Gradle module; a change to an already-tested contract in §7 (stop and re-spec); a schema change requiring a destructive migration; any "confirmed" record written from an unconfirmed proposal.

---

## 17. Result Contract

- `status`: `pass`
- `summary`: One executable Milestone 1 spec with 21 bounded tasks (9 backend/infra, 12 Android incl. docs), a fixed API subset, demo-mode contract, test plan, and a gate checklist mapped to the requested six flows.
- `artifacts`: `docs/13-milestone-1-spec.md` (this file); planned `docs/14-milestone-1-decisions.md` (T1); target trees for `backend/`, `android/`.
- `next_recommended`: `lead` → `developer` starting with T1, B1, B2, A1, A2 (phase 1); or run phase 3 first if only the demo loop must be demonstrated.
- `risks`: Android toolchain absence; wrapper jar generation; formula duplication; fixture-catalogue swap cost.
- `skill_resolution`: skills loaded — `api-and-interface-design` (single error envelope, pagination, additive contracts), `test-driven-development` (per-task tests, state-based assertions, fakes over mocks). Skipped — `oak-enrich-task` (request already scoped, no enrichment gap), `security-and-hardening` (no new untrusted-input surface beyond §7.7/§7.8, which is validated inline), `browser` (no web UI), `documentation-and-adrs` (decisions captured in `docs/14`).

`implementation_decisions_count`: 20
`testing_decisions_count`: 9
`slices_defined`: 21
