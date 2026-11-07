# Milestone 1 decisions — record

Companion to `docs/13-milestone-1-spec.md`. Decisions below are copied from spec §5 (D1–D20); nothing new is invented here.

## Decisions (D1–D20)

| # | Decision |
|---|---|
| D1 | Room is the mobile source of truth; UI reads only from Room. |
| D2 | Every write carries an idempotency key; the server dedupes and replays the stored response. |
| D3 | Proposals are not records — `meal_analyses` is separate from `meals` and never affects totals. |
| D4 | Confirmed values are user-confirmed; AI values are `ai_estimated`; every derived number carries source, confidence, calculation version and source id. |
| D5 | Deterministic code calculates totals, energy and nutrients; no model output becomes a number. |
| D6 | Allergies and dietary exclusions are hard filters that fail closed (`422 allergen_blocked`). |
| D7 | Demo mode must work with no backend and no keys (demo repositories + on-device deterministic analyzer). |
| D8 | No secrets in the APK; blank base URL forces demo mode. |
| D9 | Offline logs survive network loss and sync later; failures never delete local data. |
| D10 | User-edited values win; revisions are appended, not overwritten (slice: single device, `revision` stays 1). |
| D11 | Every camera path has a manual path; camera permission is requested only at first capture. |
| D12 | Low-quality care photo → retake prompt, but the entry and note are still saved. |
| D13 | No diagnosis, no body judgement, no "verified workout" claims; energy is labelled `Estimated`. |
| D14 | Server owns cross-device confirmed history; workout/meal/care POSTs are append-only creates keyed by `client_id`. |
| D15 | One Gradle app module (`android/app`), packages inside. |
| D16 | Koin for DI (chosen over Hilt); only Room's KSP processor. |
| D17 | Dark theme only; colors from the `docs/11` token table, verbatim. |
| D18 | System camera intent + photo picker instead of CameraX for the slice (deviation, recorded below). |
| D19 | Dev token auth, seeded user, single user per install; token stored as SHA-256 hash. |
| D20 | SQLite is the dev/test default; Postgres runs via `docker-compose`; SQLAlchemy 2.0 portable types. |

## Deliberate deviations from the docs (copied from spec §5)

| Doc says | Slice does | Why / when to upgrade |
|---|---|---|
| CameraX capture + guided overlay | System camera intent + static guide card | No CameraX dependency, no preview pipeline; upgrade in Milestone 2 when live guidance/rep counting exists. |
| Signed URLs for media | Authenticated `GET /v1/media/{id}` streaming | No object storage available; upgrade at beta. |
| Chakra Petch / Geist bundled fonts | Platform sans + monospace, token sizes kept | Font licensing/files not in repo; typography pass in design milestone. |
| Idempotency key in meal body (`docs/09` sample) | Header is authoritative; body key still accepted and echoed | Keeps `docs/09` sample representable without dual code paths. |
| Full nav incl. Discover | 5 tabs: Today, Train, Eat, Progress, Coach | Discover hidden per `docs/11`. |
| `docs/09` contract "not frozen" | Subset fixed for M1 | Additive-only changes afterwards. |

## Toolchain facts (probed 2026-11-07, not re-estimated)

| Item | Verified state | Consequence |
|---|---|---|
| JDK | Temurin 25 is ambient `JAVA_HOME`; JDK 17 absent; **JDK 21** at `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot` | Every Gradle run must set `JAVA_HOME` to the JDK 21 path first. |
| Android SDK | `D:\Dev\AndroidSdk` — platforms `android-36`, build-tools 34/35/36, licences accepted. The `C:\Users\chatu\AppData\Local\Android\Sdk` junction is dead. | `local.properties` must use `sdk.dir=D:\\Dev\\AndroidSdk`. |
| Gradle | 8.11.1 and 8.14 distributions cached; wrapper generation works offline | `gradle wrapper` generates `gradle-wrapper.jar`; never hand-author it. |
| Python | 3.14.7 locally; `pytest`, `fastapi`, `sqlalchemy`, `alembic` installed; PyPI reachable | Backend tested locally on 3.14; container image is `python:3.12-slim`. |
| Docker | CLI 29.6.2 works, **engine is down** | `docker compose config` is valid verification; `up -d db` is `not_run`. |
| Disk | `D:` has ~4.5 GB free | No binaries in git; media and build output stay ignored. |

## Accepted tradeoffs

- Two mirrored implementations of totals/energy/nutrient math (Kotlin + Python), pinned by the same formulas in spec §7.6.
- Client-declared image width/height for the care quality gate (advisory only).
- SQLite for local dev/tests; migrations proven against Postgres only via Docker/CI.
- No real auth; API mode is dev-only with a seeded bearer token.
- Media on local disk, unencrypted, no signed URLs.
- Platform fonts instead of licensed brand fonts.
- API mode (A12) may land after the acceptance gate; it is required to prove the sync contract but does not block G1–G6.

## Demo mode vs API mode

Demo is the default and needs no backend, no keys and no network.

- **Demo mode (default):** blank `tapovya.apiBaseUrl` (or `tapovya.demoMode=true`) resolves `RuntimeMode.DEMO` in `TapovyaApp`. Demo repositories read/write Room only; plan, meal analysis, care quality and weekly review are computed on-device. A persistent `DEMO` chip is shown.
- **API mode (dev only):** in `android/local.properties` (gitignored) set
  `tapovya.apiBaseUrl=http://10.0.2.2:8000` (emulator → host) and `tapovya.apiToken=<TAPOVYA_DEV_TOKEN>`.
  `RuntimeMode` becomes `API`; writes go to Room first, then sync via Retrofit/WorkManager.
- **Release builds** never inject a token; real auth is Milestone 2. The token named above is the example dev value from `backend/.env.example`, not a secret.
