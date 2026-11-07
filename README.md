# Tapovya

**Status:** Milestone 1 in progress — documentation complete, source under construction  
**Working tagline:** Your daily path to progress  
**Last updated:** 2026-11-07

Tapovya is an AI-guided Android app for training, food, skin, hair, and product decisions. A single coach presents a daily plan while specialist agents process confirmed logs, images, and preferences. The app distinguishes measured, user-confirmed, and estimated information.

## Start here

1. [Product brief](docs/01-product-brief.md) — audience, value, scope, and success criteria.
2. [Features and user journeys](docs/02-features-and-journeys.md) — screens, flows, and acceptance criteria.
3. [Android and backend architecture](docs/03-architecture-and-stack.md) — technology choices and system boundaries.
4. [AI agents](docs/04-ai-agents.md) — responsibilities, tools, contracts, and quality controls.
5. [Data and privacy](docs/05-data-privacy-and-safety.md) — records, permissions, retention, and health boundaries.
6. [Roadmap](docs/06-roadmap.md) — milestones, dependencies, and launch gates.
7. [Research and naming](docs/07-research-and-naming.md) — competitor lessons, sources, and trademark status.
8. [Decisions and open questions](docs/08-decisions.md) — choices made and launch inputs still needed.
9. [Implementation contracts](docs/09-implementation-contracts.md) — repository, API, offline and agent trace contracts.
10. [Quality and launch](docs/10-quality-and-launch.md) — tests, model evaluation and release gates.
11. [UI and UX design system](docs/11-ui-ux-design-system.md) — Heka-inspired visual direction, screens, states and Compose implementation.
12. [Motion and animation](docs/12-motion-and-animation.md) — timing, screen transitions, camera feedback, accessibility and performance.
13. **[Milestone 1 spec](docs/13-milestone-1-spec.md)** — the vertical slice: API subset, task list, tests, acceptance gate.
14. **[Milestone 1 decisions](docs/14-milestone-1-decisions.md)** — D1–D20, recorded deviations, toolchain facts, demo-vs-API mode.

Open `design/prototype.html` in a browser for a clickable mobile design preview.

## Product principle

**Capture → confirm → calculate → suggest → review.** AI can recognize and explain; trusted code calculates totals and enforces hard constraints. The user can correct any AI estimate.

## Release strategy

The first release completes a daily loop: adaptive gym/home plan, workout logging, meal photo with confirmation, guided skin/hair photos, and weekly coach review. Product discovery and live camera rep counting follow after accuracy and usability tests.

## Build status

- Documentation (`docs/01`–`14`, `design/prototype.html`): **complete**.
- Milestone 1 scaffolding (`docker-compose.yml`, `.gitignore`, `backend/Dockerfile`, `backend/.env.example`, this README): **complete**; `docker compose config` validated.
- Backend (`backend/app`, Alembic, tests) and Android (`android/`) source: **in progress by concurrent tasks**.
- Test suites, `assembleDebug` and acceptance gates G1–G8: **pending** — nothing here claims a pass yet.

## Prerequisites

| Tool | Requirement on this machine |
|---|---|
| JDK | **21** — install path `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`. JDK 17 is *not* installed and Temurin 25 is the ambient `JAVA_HOME`, so it must be overridden for Gradle. |
| Android SDK | `D:\Dev\AndroidSdk` (platforms `android-36`, build-tools 34/35/36, licences accepted). The `%LOCALAPPDATA%\Android\Sdk` junction is dead. |
| Python | 3.12+ (this machine has 3.14.7); `pip` reachable on PyPI. |
| Docker | Optional — only for Postgres. CLI 29.6.2 installed; the engine may be down. |

Pinned toolchain: Python image `python:3.12-slim`, Postgres `postgres:16`, Gradle 8.11.1 (wrapper jar tracked in git once A1 lands), JDK 21, Android compile/target SDK 35 with SDK platform `android-36` installed. Kotlin/AGP/Compose versions are pinned in `android/gradle/libs.versions.toml`.

## 10-minute setup

### Backend

```powershell
cd backend
py -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -e ".[dev]"
Copy-Item .env.example .env
pytest -q
uvicorn app.main:app --reload --port 8000
python -m app.seed          # dev user, token = TAPOVYA_DEV_TOKEN
```

Local defaults use SQLite, so no Docker is needed. Health check: `curl http://localhost:8000/v1/health`.

### Android

```powershell
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
cd android
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug   # optional, needs a device or emulator
```

`android/local.properties` (gitignored) needs `sdk.dir=D:\\Dev\\AndroidSdk`. The Gradle wrapper jar is tracked in git once the Android scaffold (A1) lands; regenerate it with `gradle wrapper` if lost — never hand-write the jar.

### Demo mode (default)

Leave `tapovya.apiBaseUrl` blank (or set `tapovya.demoMode=true`) in `local.properties`. The app then runs entirely on-device: no backend, no keys, no network. Plan, meal analysis, care quality and the weekly review are deterministic and Room is the source of truth. A persistent `DEMO` chip marks the mode. To use the API instead, set `tapovya.apiBaseUrl=http://10.0.2.2:8000` and `tapovya.apiToken=<TAPOVYA_DEV_TOKEN>`; see `docs/14`.

### Postgres via Docker (optional)

```powershell
docker compose config      # validates the file; engine not required
docker compose up -d db
$env:DATABASE_URL="postgresql+psycopg://tapovya:tapovya@localhost:5432/tapovya"
cd backend; .\.venv\Scripts\alembic upgrade head
```

The `api` service in `docker-compose.yml` is commented out so the default path never needs Docker.

## Troubleshooting

- **Gradle fails on the JDK:** set `JAVA_HOME` to the JDK 21 path before `gradlew.bat`; JDK 17 is absent and JDK 25 is too new for this AGP.
- **`SDK location not found`:** create `android/local.properties` with `sdk.dir=D:\\Dev\\AndroidSdk`; do not point at `AppData\Local\Android\Sdk`.
- **`gradle-wrapper.jar` missing:** it is tracked in git once A1 lands — restore it from git, or run `gradle wrapper` (Gradle 8.11.1/8.14 cached, works offline); never hand-write the binary.
- **`docker compose up` fails:** the Docker engine may be down on this machine; `docker compose config` and SQLite-mode pytest still work.
- **`pip install` cannot reach packages:** PyPI was reachable at probe time; check network/VPN before blaming the lockfile.

## Known limitations

- No AI provider, no keys: analysis is a deterministic stub (`stub-analyzer-v1`) over fixture foods.
- No real authentication — a single seeded dev bearer token; API mode is dev-only.
- Media stored unencrypted on local disk without signed URLs.
- CameraX, left/right/scalp guided capture and rep counting are deferred.
- Fixture food catalogue is indicative, not a market catalogue.
- Android verification is `not_run` until the build is integrated; see `docs/13` §12–13.
