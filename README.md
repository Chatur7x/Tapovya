<p align="center">
  <img src="design/brand/readme-hero.svg" alt="Tapovya — move, nourish, evolve" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/Chatur7x/Tapovya/releases"><img alt="Android preview" src="https://img.shields.io/badge/Android-preview-C8F36A?style=for-the-badge&labelColor=090A0A" /></a>
  <img alt="Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Compose-F3F1E9?style=for-the-badge&labelColor=090A0A" />
  <img alt="Local first" src="https://img.shields.io/badge/local-first-FF826D?style=for-the-badge&labelColor=090A0A" />
</p>

<p align="center"><strong>Train. Eat. Understand.</strong><br />A personal wellness companion built around honest evidence and daily practice.</p>

Tapovya brings training, food, product ingredients, and skin and hair progress into one Android app. You can start in a fully offline demo without an account or server. An optional FastAPI backend supports accounts and basic sync, but cloud AI, retailer feeds, and billing are disabled in this preview.

> [!IMPORTANT]
> This is an **early Android preview**, not a medical device or a production SaaS service. Camera estimates and simulated meal analysis need your review. Cross-device edits and photo recovery are incomplete. Read [Current limitations](#current-limitations) before connecting a real account.

## Get the app

Download the latest APK from [GitHub Releases](https://github.com/Chatur7x/Tapovya/releases). Install it on Android 8.0 or later and choose **Explore in demo mode** for synthetic sample data, or **Start fresh** for your own local records. Android may ask you to allow installation from your browser or file manager.

The release APK is signed with a dedicated project key and is separate from developer debug installs. If you previously installed a debug build of Tapovya, Android will require you to uninstall that build before installing the release APK. Back up any local data first; uninstalling clears it.

## What you can do today

| Journey | In the Android preview | What to keep in mind |
|---|---|---|
| **Train** | Plan and log gym, home, calisthenics, and martial arts sessions; timers, sets, reps, effort, and energy ranges | Camera rep counting supports squats, push-ups, and bicep curls; physical-device accuracy still needs calibration |
| **Eat** | Log meals manually or submit a photo for a review-and-confirm flow | Offline photo analysis is clearly marked **simulated**; nutrition and portions are estimates |
| **Choose products** | Scan a barcode or ingredient label and inspect ingredient notes | Retailer stock, prices, and shopping recommendations are not connected |
| **Track skin & hair** | Keep a local photo journal and compare entries | Photos do not yet restore to another phone |
| **See progress** | Review trends across your own logs and a weekly summary | Insights depend on what you record; they are not diagnoses |
| **Ask the coach** | Chat with guidance labeled as your data, general guidance, or an estimate | Hosted AI is disabled by default |

The design uses a charcoal canvas, lime action color, restrained coral accents, and a new living mark: a person in motion growing through four organic forms. [View the brand assets](design/brand/README.md).

## Build from source

### Android app

You need Android Studio with Android SDK 35 and a full JDK 17 or newer. JDK 21 is used for the verified Windows build.

```bash
cd android
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Open `android/` in Android Studio and press **Run**, or install `android/app/build/outputs/apk/debug/app-debug.apk`. The app works offline without the backend.

### Optional backend

You need Python 3.12 or newer. SQLite is the simplest local path.

```bash
cd backend
python -m venv .venv
source .venv/bin/activate          # Windows: .venv\Scripts\activate
pip install -r requirements.txt -r requirements-dev.txt
alembic upgrade head
uvicorn app.main:app --reload --port 8000
```

The API docs are at `http://localhost:8000/docs`. For PostgreSQL with Compose, create a repository-root `.env` containing `TAPOVYA_DB_PASSWORD=<a strong random password>`, then run `docker compose up -d db api`. Docker deployment has not yet been verified on the target server; see [the deployment handoff](deploy/README.md).

In the app, use **Settings → Sync with your server**. The Android emulator reaches a host backend at `http://10.0.2.2:8000`; physical devices need a reachable server URL. Remote production servers require HTTPS. Never put API keys in the APK.

### Project layout

```text
android/       Native Kotlin, Jetpack Compose, Room, CameraX, ML Kit
backend/       FastAPI, SQLAlchemy, Alembic, optional sync and AI adapters
design/        Brand assets and UI prototype
docs/          Product, design, architecture, privacy, audits, implementation
deploy/        Own-server deployment handoff
```

## How it works

```mermaid
flowchart LR
    A[Android app] --> B[Room local data]
    A --> C[On-device camera and ML Kit]
    A -. Optional HTTPS sync .-> D[FastAPI]
    D --> E[(PostgreSQL or SQLite)]
    D -. Disabled by default .-> F[Image-capable AI provider]
    D -. Disabled by default .-> G[Product data provider]
```

Local records and consent are the default. The app labels simulated analysis; connected photo analysis sends an image to a configured model only after cloud consent. Authentication tokens are stored through Android Keystore encryption. [Privacy and data handling](docs/05-data-privacy-and-safety.md) · [Architecture](docs/03-architecture-and-stack.md) · [Implementation contracts](docs/09-implementation-contracts.md).

## Quality and current limitations

The last local verification passed **46 Android unit tests**, debug and release Android lint, **56 backend tests**, and Ruff. The debug app launched on a Pixel 8a; an emulator covered onboarding, navigation, workout and meal flows, and a basic sync round trip. The signed release APK passed signature and package checks. See the [deep audit](docs/17-deep-audit-2026-11-08.md) for evidence and unresolved risks.

- Sync does not yet resolve competing edits to the same record across devices, and full history pulls are not paginated.
- Journal photos stay on the original device. Account recovery and email verification are not implemented.
- Camera rep accuracy, barcode/OCR behavior, accessibility, and the production server need broader physical-device verification.
- Live retailer recommendations, hosted AI quality, Health Connect, payments, and public SaaS operations are not available in this preview.

**Use the offline demo to explore the experience.** It seeds synthetic data and does not require signup. The project is under active development; [implementation status](IMPLEMENTATION_STATUS.md) is the source of truth for what runs today.

## Documentation and credits

[Feature journeys](docs/02-features-and-journeys.md) · [AI agents](docs/04-ai-agents.md) · [UI system](docs/11-ui-ux-design-system.md) · [Motion](docs/12-motion-and-animation.md) · [Roadmap](docs/06-roadmap.md)

Chakra Petch, Geist, and Geist Mono are bundled under the SIL Open Font License. See [third-party notices](LICENSE-NOTICES.md). Tapovya offers general wellness guidance, not medical advice.
