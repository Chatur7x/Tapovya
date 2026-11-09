# Android UI contracts — Milestone 1 (frozen)

**Status:** Frozen at A1+A2. Feature agents (A6–A11) build against these contracts.
**Sources:** `docs/11-ui-ux-design-system.md` (tokens), `docs/12-motion-and-animation.md` (motion),
`docs/13-milestone-1-spec.md` §6.3, §9.1, §10.
**Verified by:** `:app:assembleDebug` on 2026-11-07 (APK produced, see §11).

The app shell, theme and shared components are done. The nine feature screens are
placeholders with final signatures. **Replace a screen file; never edit a frozen file.**

---

## 1. Module and toolchain

Single Gradle module `:app`, package `app.tapovya`, JVM target 17, dark theme only.

| Thing | Pinned value |
|---|---|
| Gradle wrapper | 8.11.1 (generated, not hand-authored) |
| AGP | 8.7.3 |
| Kotlin / Compose compiler | 2.0.21 |
| KSP | 2.0.21-1.0.28 |
| compileSdk / targetSdk / minSdk | 36 / 35 / 26 |
| Compose BOM | 2025.04.01 |
| Room / Koin / WorkManager | 2.6.1 / 4.0.0 / 2.9.1 |
| navigation-compose / activity-compose / lifecycle | 2.8.5 / 1.9.3 / 2.8.7 |
| coroutines / serialization-json | 1.9.0 / 1.7.3 |
| retrofit / okhttp / retrofit-kotlinx-serialization | 2.11.0 / 4.12.0 / 1.0.0 |
| exifinterface / junit / coroutines-test | 1.3.7 / 4.13.2 / 1.9.0 |

Versions live only in `android/gradle/libs.versions.toml`. Every listed version resolved
without substitution; nothing needed recording in `docs/14` for A1.

Wrapper regeneration (from `android/`; the 8.14 distribution was already cached):

```powershell
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
& "D:\Dev\.gradle\wrapper\dists\gradle-8.14-bin\38aieal9i53h9rfe7vjup95b9\gradle-8.14\bin\gradle.bat" `
  wrapper --gradle-version 8.11.1 --offline
```

`local.properties` (gitignored) supplies `sdk.dir` and optional `tapovya.*` values.
`local.properties.example` is committed.

---

## 2. File ownership rule

Feature agents own **only**:

```text
android/app/src/main/java/app/tapovya/ui/<feature>/<Feature>Screen.kt
android/app/src/main/java/app/tapovya/ui/<feature>/<Feature>ViewModel.kt
android/app/src/main/res/values/strings_<feature>.xml
```

They may **add** files inside their own `ui/<feature>/` package (e.g. local composables)
and their own `strings_<feature>.xml`, with every key prefixed `onboarding_`, `today_`,
`train_`, `eat_`, `care_`, `progress_`, `coach_` as appropriate.

They must **not** edit:

| Frozen file | Why |
|---|---|
| `ui/nav/Routes.kt` | route names, tab set, argument keys |
| `ui/nav/TapovyaNavHost.kt` | navigation graph and screen wiring |
| `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`, `Motion.kt` | design tokens |
| `ui/components/TapovyaCard.kt` | record surface |
| `ui/components/ProvenanceLabel.kt` | source labels |
| `ui/components/DemoBadge.kt` | demo chip |
| `ui/components/StateViews.kt` | loading/empty/offline/error/partial |
| `ui/components/PlaceholderScreen.kt` | shared placeholder body (unused once all screens land; A13 may delete it) |
| `app/build.gradle.kts`, `gradle/libs.versions.toml`, `AndroidManifest.xml` | shared build surface |
| `res/values/strings.xml` | generic app strings only |

If a frozen API is insufficient, raise it to `lead` and re-spec — do not fork or
"fix locally" a shared file, and do not change a frozen screen signature.

`di/AppModule.kt` is **not** frozen: A4 adds Room/DAOs, A5/A12 add repositories.
`ui/nav/TapovyaNavHost.kt` exposes one parameter (`startDestination`) so launch gating
can be switched on without editing the file.

Screens must stay stateless: immutable UI state in, event callbacks out. ViewModels are
obtained with `koinViewModel()` and read repositories; screens never call network.

---

## 3. Routes (frozen)

| Route constant | Pattern | Arguments | Screen | Bottom bar |
|---|---|---|---|---|
| `Routes.ONBOARDING` | `onboarding` | — | `OnboardingScreen` | hidden |
| `Routes.TODAY` | `today` | — | `TodayScreen` | **tab** |
| `Routes.TRAIN` | `train` | — | `TrainScreen` | **tab** |
| `Routes.SESSION` | `session/{mode}` | `mode: String` (`Routes.ARG_MODE`) | `SessionScreen` | hidden |
| `Routes.EAT` | `eat` | — | `EatScreen` | **tab** |
| `Routes.MEAL_REVIEW` | `mealReview/{analysisId}` | `analysisId: String` (`Routes.ARG_ANALYSIS_ID`) | `MealReviewScreen` | hidden |
| `Routes.CARE` | `care` | — | `CareCaptureScreen` | hidden |
| `Routes.PROGRESS` | `progress` | — | `ProgressScreen` | **tab** |
| `Routes.COACH` | `coach` | — | `CoachScreen` | **tab** |

Build routes with `Routes.session(mode)` and `Routes.mealReview(analysisId)` — never
string-concatenate them at a call site.

Shell behaviour:

- Start destination defaults to `Routes.TODAY`; `TapovyaNavHost` accepts `startDestination: String`.
- Tab taps use `popUpTo(startDestination) { saveState = true }` + `launchSingleTop` +
  `restoreState`, so per-tab state is preserved.
- Bottom bar shows only on the five tab routes. Its transition is a 160 ms crossfade
  (`TapovyaMotion.QuickMillis`).
- Back-stack effects are fixed: onboarding `onDone` clears onboarding; session
  `onFinished` returns to Train; meal review `onSaved` returns to Eat; care `onSaved`
  pops.

---

## 4. Tab set (frozen)

`TapovyaTab` enum in `Routes.kt`, in this order:

| Entry | Route | Label string |
|---|---|---|
| `Today` | `today` | `R.string.tab_today` |
| `Train` | `train` | `R.string.tab_train` |
| `Eat` | `eat` | `R.string.tab_eat` |
| `Progress` | `progress` | `R.string.tab_progress` |
| `Coach` | `coach` | `R.string.tab_coach` |

Icons are inline 24dp line `ImageVector`s in `Routes.kt` (sun, dumbbell, bowl, bars,
bubble) so the app does not depend on `material-icons-extended`. Do not replace the
tab set or add a sixth tab.

---

## 5. Frozen screen signatures

These are exact. Placeholder bodies are non-interactive; feature agents replace the
body, not the parameters.

```kotlin
@Composable fun OnboardingScreen(onDone: () -> Unit)

@Composable fun TodayScreen(
    onOpenTrain: () -> Unit,
    onOpenEat: () -> Unit,
    onOpenCare: () -> Unit,
    onOpenCoach: () -> Unit,
)

@Composable fun TrainScreen(onStartSession: (String) -> Unit)   // mode: gym|home|calisthenics|sport

@Composable fun SessionScreen(
    mode: String,
    onFinished: () -> Unit,
    onBack: () -> Unit,
)

@Composable fun EatScreen(
    onOpenMealReview: (String) -> Unit,   // analysisId
    onBack: () -> Unit,
)

@Composable fun MealReviewScreen(
    analysisId: String,
    onSaved: () -> Unit,
    onBack: () -> Unit,
)

@Composable fun CareCaptureScreen(onSaved: () -> Unit, onBack: () -> Unit)

@Composable fun ProgressScreen(onOpenCoach: () -> Unit)

@Composable fun CoachScreen(onBack: () -> Unit)
```

Replaceable file map:

| Signature | File | Task |
|---|---|---|
| `OnboardingScreen` | `ui/onboarding/OnboardingScreen.kt` | A6 |
| `TodayScreen` | `ui/today/TodayScreen.kt` | A7 |
| `TrainScreen`, `SessionScreen` | `ui/train/TrainScreen.kt`, `ui/train/SessionScreen.kt` | A8 |
| `EatScreen`, `MealReviewScreen` | `ui/eat/EatScreen.kt`, `ui/eat/MealReviewScreen.kt` | A9 |
| `CareCaptureScreen` | `ui/care/CareCaptureScreen.kt` | A10 |
| `ProgressScreen`, `CoachScreen` | `ui/progress/ProgressScreen.kt`, `ui/coach/CoachScreen.kt` | A11 |

---

## 6. Component APIs (frozen)

All in `app.tapovya.ui.components`.

```kotlin
// TapovyaCard.kt — record surface: surface fill, 1dp border, 12dp corners, 16dp padding.
@Composable fun TapovyaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,          // null => read-only card
    content: @Composable ColumnScope.() -> Unit,
)

// ProvenanceLabel.kt — required on every record/value surface.
enum class Provenance(@StringRes val labelRes: Int) {
    YouLogged, Estimated, CameraPhoto, Demo    // "You logged", "Estimated", "Camera photo", "Demo"
}
@Composable fun ProvenanceLabel(provenance: Provenance, modifier: Modifier = Modifier)

// DemoBadge.kt — persistent DEMO chip; visible in demo mode (spec §9.3).
@Composable fun DemoBadge(modifier: Modifier = Modifier)

// StateViews.kt — every feature screen renders these five states.
@Composable fun LoadingState(message: String = "Loading…", modifier: Modifier = Modifier)
@Composable fun EmptyState(title: String, message: String? = null, modifier: Modifier = Modifier)
@Composable fun OfflineState(message: String = "You're offline…", modifier: Modifier = Modifier)
@Composable fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier)
@Composable fun PartialResultState(message: String, modifier: Modifier = Modifier)

// PlaceholderScreen.kt — current placeholder body; feature agents do not call it.
@Composable fun PlaceholderScreen(
    title: String,
    detail: String = "This screen arrives in a later milestone.",
    modifier: Modifier = Modifier,
)
```

Rules:

- Colour is never the only signal: provenance, offline, partial and error states carry text.
- `ErrorState` is the only state view with an action (`Retry`); do not add fake controls elsewhere.
- One `DemoBadge` per screen surface where demo data appears; `ProvenanceLabel` on every
  record/value row.

---

## 7. Theme tokens (frozen names)

`ui/theme/Color.kt`, values verbatim from `docs/11`. `MaterialTheme.colorScheme` maps
these; use `MaterialTheme.colorScheme.*` in UI code, and the named vals only when a
token has no scheme slot.

| Kotlin val | Value | Scheme slot | Use |
|---|---|---|---|
| `TapovyaBackground` | `#090A0A` | `background` | canvas |
| `TapovyaSurface` | `#141615` | `surface` | cards/sheets |
| `TapovyaSurfaceRaised` | `#1D201E` | `surfaceVariant`, `primaryContainer` | raised/selected |
| `TapovyaBorder` | `#343936` | `outline`, `outlineVariant` | dividers, 1dp edges |
| `TapovyaTextPrimary` | `#F3F1E9` | `onBackground`, `onSurface` | main copy |
| `TapovyaTextSecondary` | `#AAAFA9` | `onSurfaceVariant` | supporting copy |
| `TapovyaAccent` | `#C9F27A` | `primary` | primary action, progress |
| `TapovyaAccentText` | `#10140B` | `onPrimary`, `onSecondary` | text on accent |
| `TapovyaWarning` | `#F7BF6A` | `tertiary` | review/uncertainty, partial |
| `TapovyaError` | `#F18F87` | `error` | blocking errors |
| `TapovyaSuccess` | `#A6DCC2` | `secondary` | confirmed |

Shapes: `extraSmall` 4dp, `small` 8dp, `medium` 12dp (cards), `large` 16dp,
`extraLarge` 20dp (buttons use `small` = 8dp).

Typography (`ui/theme/Type.kt`, no bundled fonts): `TapovyaSans = FontFamily.SansSerif`,
`TapovyaMono = FontFamily.Monospace`. Sizes: displaySmall 32, headlineMedium 28,
headlineSmall 24, titleLarge 20, titleMedium 16, bodyLarge 16/24, bodyMedium 14/20,
bodySmall 13/18, labelLarge 14, labelMedium 12 mono, labelSmall 11 mono. Never set
essential information below 11sp.

Motion (`ui/theme/Motion.kt`, `TapovyaMotion`):

| Token | Value | Use |
|---|---|---|
| `PressMillis` | 100 | pressed/focus (docs/12 instant + 80–140 ms press) |
| `QuickMillis` | 160 | chips, checks, bottom-bar crossfade (quick) |
| `StandardMillis` | 250 | screen content, sheets (standard) |
| `DeliberateMillis` | 400 | weekly reveal, chart update (deliberate) |
| `StaggerMillis` | 40 | initial card stagger, max 4 items |
| `EaseOut` | `FastOutSlowInEasing` | general ease-out |
| `Emphasized` | `CubicBezierEasing(0.05, 0.7, 0.1, 1)` | content enter |
| `SoftSpring` | no-bounce, medium-low stiffness | interruptible physical elements |

Motion presents state only. A screen must remain correct at animator scale 0; never let
an animation callback write a record.

---

## 8. Strings and resources

- `res/values/strings.xml` holds app name, tab labels, generic state copy, provenance
  labels and placeholder copy only — frozen.
- Feature copy goes in `res/values/strings_<feature>.xml` (e.g. `strings_today.xml`),
  key-prefixed by feature. This keeps feature agents out of shared files.
- Copy rules from `docs/05`/spec R13: energy is "Estimated"; no diagnosis, body
  judgement, or certainty claims.

---

## 9. BuildConfig and demo mode

`app/build.gradle.kts` generates three fields, sourced from `-P` properties or
`local.properties`:

| Field | Default | Meaning |
|---|---|---|
| `BuildConfig.API_BASE_URL` | `""` | blank forces demo mode |
| `BuildConfig.API_TOKEN` | `""` | dev-only bearer token |
| `BuildConfig.DEMO_MODE` | `true` | demo when true or URL blank |

Verified in the built debug APK: `API_BASE_URL=""`, `API_TOKEN=""`, `DEMO_MODE=true`.
The default APK therefore contains no endpoint or credential (spec §9.1, R14).

Runtime mode resolution (`DEMO` if `DEMO_MODE || API_BASE_URL.isBlank()`, bound in Koin)
belongs to A3–A5; only the BuildConfig surface is frozen here.

---

## 10. Manifest surface

Declared now: `INTERNET`, `CAMERA` (camera optional feature), `TapovyaApp`,
`MainActivity` (exported launcher), and `FileProvider` with authority
`${applicationId}.fileprovider` → `res/xml/file_paths.xml` (`cache-path` named `camera`,
path `camera/`). A10 writes camera files through that provider; the authority is
`"${BuildConfig.APPLICATION_ID}.fileprovider"`.

There is no launcher icon asset yet (no mipmap), by design for A1.

---

## 11. Verification record (A1+A2)

```powershell
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
cd android
.\gradlew.bat :app:assembleDebug
```

Result: `BUILD SUCCESSFUL`, exit code 0.

- APK: `android/app/build/outputs/apk/debug/app-debug.apk`, 12,928,603 bytes.
- BuildConfig checked in the generated file (values in §9).
- Merged manifest checked: both permissions, `TapovyaApp`, `MainActivity`,
  `FileProvider` authority `app.tapovya.fileprovider`.
- Device launch not run: no emulator/device was attached; the shell is build-verified only.

---

## 12. Known deviations and follow-ups

1. `themes.xml` uses `android:Theme.Material.NoActionBar`, not `Theme.Material3.*`,
   because the app has no `com.google.android.material` dependency (all UI is Compose).
   The window paints `#090A0A` before the first frame; Compose owns in-app theming.
2. Accent is `#C9F27A` from `docs/11` (the only token table). No other source was used.
3. `androidx.core:core-ktx` is declared explicitly (FileProvider + `enableEdgeToEdge`);
   it is an AndroidX transitive of activity-compose anyway, so the dependency budget holds.
4. Added one frozen shared file, `PlaceholderScreen.kt`, so the nine placeholders are
   non-interactive and consistent. It can be deleted in A13 when unused.
5. Tab icons are inline `ImageVector`s; `material-icons-extended` was deliberately avoided.
6. Release build type does not yet force `DEMO_MODE=false` or strip the token. Release is
   out of Milestone 1 scope; wire this with A12/auth before any release build is produced.
7. `android/.gitignore` covers `local.properties`, `.gradle/`, `build/`, `app/build/`.
   The root `.gitignore` is owned by T1.

---

## 13. Ownership summary (read this before coding)

```text
Frozen now:  ui/theme/*, ui/nav/*, ui/components/*, strings.xml, manifest, build files
Replace:     ui/<feature>/<Feature>Screen.kt  (keep the signature)
Add:         ui/<feature>/*ViewModel.kt, res/values/strings_<feature>.xml
Never:       edit another feature's files, a frozen file, or a route/signature
```

When in doubt, the answer is "add a file in my package, keep the shared contract".
