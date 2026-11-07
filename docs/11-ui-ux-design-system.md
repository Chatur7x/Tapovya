# UI and UX design system

**Reference:** [Heka](https://useheka.com/), inspected 2026-11-07. The reference page uses a nearly black background, warm off-white text, bold geometric headlines, thin rectangular outlines, dotted/halftone texture, small uppercase mono labels, and large editorial sections. Browser inspection showed Chakra Petch headings, Geist body text, and Geist Mono utility text. Tapovya adapts these traits into a distinct Android health app; it does not reuse Heka's logo, imagery, copy, or page composition.

## Art direction

**Theme:** dark, focused, energetic, calm enough for daily use. Think training instrument rather than gaming dashboard. Use a subtle grid/halftone only in onboarding, hero cards and empty states; keep records and forms clear. The logo direction is a simple rising path or four-point progression mark, never religious iconography used as decoration.

## Tokens

| Token | Value | Use |
|---|---|---|
| `background` | `#090A0A` | Main canvas |
| `surface` | `#141615` | Cards and sheets |
| `surfaceRaised` | `#1D201E` | Selected/raised state |
| `border` | `#343936` | Dividers and card edges |
| `textPrimary` | `#F3F1E9` | Main copy |
| `textSecondary` | `#AAAFA9` | Supporting copy |
| `accent` | `#C9F27A` | Primary action and progress highlight |
| `accentText` | `#10140B` | Text on accent |
| `warning` | `#F7BF6A` | Review needed / uncertainty |
| `error` | `#F18F87` | Blocking errors and reactions |
| `success` | `#A6DCC2` | Confirmed state |

The lime accent gives Tapovya its own identity while preserving Heka's high-contrast restraint. Colour is never the only way to convey source, status, or health meaning. Offer a light theme later; release 1 is dark-first but respects system contrast and text scaling.

## Typography

- **Display and major headings:** Chakra Petch SemiBold/Bold, 28–36sp on mobile. Keep sentence case and short lines.
- **Body and forms:** Geist Regular/Medium, 14–18sp with comfortable line height. Fallback to the platform sans font where scripts lack glyph coverage.
- **Labels, numbers, and data provenance:** Geist Mono Medium, 11–14sp. Never use 10sp for essential information even though Heka's web button does.
- **Indic languages:** assess script coverage and choose a separate suitable typeface before localization; do not force Latin display fonts onto Devanagari or other scripts.
- Bundle licensed font files and notices in the Android project after checking the source license; the prototype uses network font imports only for design review. [Geist source](https://vercel.com/font), [Chakra Petch source](https://fonts.google.com/specimen/Chakra+Petch).

## Layout and components

- 8dp spacing grid; 16dp page gutters; cards use 1dp borders and 12dp corners. Buttons use 8dp corners. Avoid Heka's completely square controls where that would reduce Android usability.
- Minimum 48dp touch targets, clear focus states, TalkBack labels, and text scaling. [Android Compose accessibility](https://developer.android.com/codelabs/jetpack-compose-accessibility).
- Primary button: accent fill, dark text, verb-led label. Secondary button: border and neutral fill. Destructive button: explicit wording and confirmation.
- Cards use a small mono category label, strong headline/value, explanatory sentence, and one clear action.
- Progress charts show units, period, source and uncertainty; never rely on decorative rings alone.
- Motion is brief and functional: card reveal, capture confirmation, progress change. Respect reduced-motion settings.
- Detailed timing, choreography, camera feedback and reduced-motion rules are in [Motion and animation](12-motion-and-animation.md).

## Information architecture

Release 1 bottom navigation: **Today, Train, Eat, Progress, Coach**. A top-right profile control opens settings, privacy, and data export. Discover appears as a contextual entry from Eat and Care until the product catalogue is ready for its own tab. The main floating capture action opens **Workout, Meal, Skin, Hair, Product** shortcuts, with manual alternatives next to camera options.

## Screen specifications

### 1. Onboarding

Three short steps: goals; activity and equipment; food and care preferences. Show a sample plan before requesting an account. Explain camera access at first capture. Skip is available for sensitive inputs. Success state presents today's first action.

### 2. Today

Header: date, greeting, profile. Hero: “Your next step” with today's primary action. Beneath: workout card, meal suggestion, skin/hair reminder, and small progress summary. A coach note explains why the plan changed. Do not crowd the initial screen with calories and scores.

### 3. Train

Mode selector: Gym / Home / Calisthenics / Sport. Show session length, equipment, exercise list and substitutions before Start. During session: large timer, current exercise, set values, rest control and optional camera toggle. Finish screen separates observed reps, user-entered load and estimated energy.

### 4. Eat

Primary “Log a meal” action and alternatives: photo, barcode, voice, text. Analysis shows each proposed item as editable, asks about portions and hidden ingredients, then previews nutrients before confirmation. Daily totals only update after Save.

### 5. Skin and hair

Guided capture overlay aligns face/scalp views. Show light/focus feedback before shutter. Timeline compares matching angles. Product routine and reactions are logged separately from visual observations. Copy avoids appearance judgement.

### 6. Progress

Tabs: Training / Nutrition / Skin / Hair. Each has a small set of trend cards, date range, data provenance and an explanation of what can and cannot be inferred. User can inspect the underlying entries.

### 7. Coach

Conversation plus structured plan proposals. Changes show “Why”, “What changes”, and Accept/Edit/Decline. Agent uncertainty appears in plain language, not a false precision percentage.

### 8. Discover (release 2)

Product search and scan, side-by-side comparison and clear filters. Explain serving size, ingredients, allergy conflicts, price, source freshness and sponsored status. No universal “chemical-free” label.

## Key interaction states

Every feature specifies loading, empty, offline, low-confidence, permission-denied, error and success states. Camera denied routes to manual logging. Network failure saves a pending local record. AI failure preserves the photo and offers manual entry. Progress photos with inconsistent light are marked incomparable rather than silently scored.

## Frontend implementation in Compose

Use Material 3 as an accessible component foundation, then define Tapovya `ColorScheme`, `Typography`, shapes and components. Implement screens as stateless composables receiving immutable UI state and event callbacks; ViewModels assemble data from repositories. Navigation uses typed routes. Preview each state with Compose previews and screenshot tests for representative phone sizes. Camera and media processing sit behind feature interfaces so preview screens use fake data. [Material 3 Compose](https://developer.android.com/develop/ui/compose/designsystems/material3).

## Design review artifact

`design/prototype.html` is a self-contained, clickable visual prototype for the principal mobile screens. It is a design reference, not the production Android frontend. The production implementation is native Kotlin/Compose as specified above.

